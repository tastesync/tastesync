package com.ssafy.tastesync.model.service.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import org.springframework.stereotype.Component;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.config.AiProperties;
import com.ssafy.tastesync.model.dao.AttractionDao;
import com.ssafy.tastesync.model.dao.TripPreferenceDao;
import com.ssafy.tastesync.model.dto.Attraction;
import com.ssafy.tastesync.model.dto.Trip;
import com.ssafy.tastesync.model.dto.enums.InterestTag;
import com.ssafy.tastesync.model.service.ai.dto.AnonymousPreference;
import com.ssafy.tastesync.model.service.ai.dto.Candidate;
import com.ssafy.tastesync.model.service.ai.dto.CandidateSet;

import lombok.RequiredArgsConstructor;

/**
 * AI 후보 선정 (설계 그림 3-21, 명세 F08 2번).
 * 여행 지역의 시범 데이터 관광지(체류 시간과 태그가 있는 행)에서 참여자 관심 분야로 candidateLimit(30)곳을 고른다.
 * 시범 데이터가 minCandidates(5)곳 미만이면 I006 이다.
 * <p>
 * 점수 (평균 일치도 + 최소 개인 일치도, 0 ~ 2)
 * <ul>
 *   <li>개인 일치도: 그 사람이 고른 태그 중 관광지 태그와 겹치는 비율 (0 ~ 1)</li>
 *   <li>동점이면 무작위 순서</li>
 * </ul>
 * 고르는 순서 (한 사람 취향이나 한 태그로 쏠리지 않게)
 * <ol>
 *   <li>모두 만족: 참여자 전원과 태그가 하나 이상 겹치는 곳. 최대 candidateLimit 의 절반까지,
 *       참여자들이 고른 태그를 돌아가며 점수 순으로 고른다</li>
 *   <li>사람별 몫: 일부만 만족하는 곳(전원과 겹치지는 않는 곳)에서, 참여자를 돌아가며 그 사람 태그와 겹치는 곳을
 *       하나씩 고른다. 남은 자리가 참여자 수만큼 고르게 나뉜다. 한 사람 안에서도 그 사람의 태그를 돌아가며 고르고,
 *       맞는 곳이 떨어진 사람은 건너뛴다</li>
 *   <li>그래도 자리가 남으면 누군가와 겹치는 곳을 태그를 돌아가며 채우고, 마지막으로 나머지를 점수 순으로 채운다</li>
 * </ol>
 * 예: 3명, 모두 만족 15곳이면 남은 15자리는 사람마다 자기 태그에 맞는 곳을 5곳 이상 받는다.
 * <p>
 * 선호를 입력하지 않은 참여자는 계산과 AI 전송에서 뺀다. 아무도 입력하지 않았으면 무난한 기본 선호
 * {@link #DEFAULT_PREFERENCE} 한 사람분으로 고르고, AI 에도 그 선호를 보낸다 (회의 M6, 12-15 변경).
 */
@Component
@RequiredArgsConstructor
public class CandidateSelector {

    /** 아무도 선호를 입력하지 않았을 때 쓰는 무난한 기본 선호: 자연, 바다, 맛집, 카페. */
    static final AnonymousPreference DEFAULT_PREFERENCE = new AnonymousPreference(
            List.of(InterestTag.NATURE, InterestTag.SEA, InterestTag.RESTAURANT, InterestTag.CAFE));

    private final AttractionDao attractionDao;
    private final TripPreferenceDao tripPreferenceDao;
    private final AiProperties properties;

    public CandidateSet select(Trip trip) {
        List<Attraction> pool = new ArrayList<>(attractionDao.findTagged(trip.getSidoCode()));
        if (pool.size() < properties.minCandidates()) {
            throw new BusinessException(ResCode.I006);
        }
        List<AnonymousPreference> submitted = tripPreferenceDao.findByMembers(trip.getTripId()).stream()
                .map(row -> InterestTag.fromCsv(row.getInterestTags()))
                .filter(tags -> !tags.isEmpty())
                .map(AnonymousPreference::new)
                .toList();
        List<AnonymousPreference> preferences = submitted.isEmpty() ? List.of(DEFAULT_PREFERENCE) : submitted;

        // 섞은 뒤 안정 정렬하면 같은 점수끼리는 무작위 순서가 된다
        Collections.shuffle(pool);
        List<Scored> ranked = pool.stream()
                .map(attraction -> Scored.of(attraction, preferences))
                .sorted(Comparator.comparingDouble(Scored::score).reversed())
                .toList();

        int limit = properties.candidateLimit();
        List<InterestTag> groupTags = preferences.stream()
                .flatMap(preference -> preference.interestTags().stream())
                .distinct()
                .toList();
        Set<Scored> picked = new LinkedHashSet<>();
        // 1. 모두 만족 (최대 절반)
        pickByRotation(new TagRotation(ranked.stream().filter(Scored::matchesAll).toList(), groupTags),
                limit / 2, picked);
        // 2. 일부만 만족하는 곳을 사람별로 고르게
        pickPerMember(ranked, preferences, limit, picked);
        // 3. 남은 자리: 누군가와 겹치는 곳을 태그를 돌아가며, 그다음 나머지를 점수 순으로
        pickByRotation(new TagRotation(ranked, groupTags), limit, picked);
        ranked.stream().filter(scored -> !picked.contains(scored)).limit(limit - picked.size()).forEach(picked::add);

        List<Candidate> candidates = picked.stream().map(scored -> Candidate.from(scored.attraction())).toList();
        return new CandidateSet(candidates, preferences);
    }

    /** 고른 곳이 upTo 곳이 될 때까지 rotation 에서 꺼낸다. rotation 이 떨어지면 멈춘다. */
    private static void pickByRotation(TagRotation rotation, int upTo, Set<Scored> picked) {
        while (picked.size() < upTo) {
            Scored next = rotation.next(picked);
            if (next == null) {
                return;
            }
            picked.add(next);
        }
    }

    /**
     * 2단계. 전원을 만족하지는 않고 그 사람과는 겹치는 곳을, 참여자를 돌아가며 하나씩 고른다.
     * 모두 만족하는 곳을 여기서 다시 고르면 공통 태그만 늘어나므로 뺀다.
     */
    private static void pickPerMember(List<Scored> ranked, List<AnonymousPreference> preferences, int limit,
                                      Set<Scored> picked) {
        List<TagRotation> rotations = preferences.stream()
                .map(preference -> new TagRotation(
                        ranked.stream().filter(scored -> !scored.matchesAll() && scored.matches(preference)).toList(),
                        preference.interestTags()))
                .toList();
        boolean progressed = true;
        while (picked.size() < limit && progressed) {
            progressed = false;
            for (TagRotation rotation : rotations) {
                if (picked.size() >= limit) {
                    return;
                }
                Scored next = rotation.next(picked);
                if (next != null) {
                    picked.add(next);
                    progressed = true;
                }
            }
        }
    }

    /**
     * 점수 순 목록에서 태그를 돌아가며 하나씩 꺼낸다. 이번 태그에 남은 곳이 없으면 다음 태그로 넘어가고,
     * 모든 태그가 떨어지면 null 이다. 이미 뽑힌 곳은 건너뛴다.
     */
    private static final class TagRotation {

        private final List<Scored> ranked;
        private final List<InterestTag> tags;
        private int turn;

        TagRotation(List<Scored> ranked, List<InterestTag> tags) {
            this.ranked = ranked;
            this.tags = tags;
        }

        Scored next(Set<Scored> picked) {
            for (int tried = 0; tried < tags.size(); tried++) {
                InterestTag tag = tags.get(turn++ % tags.size());
                Scored found = first(picked, scored -> scored.tags().contains(tag));
                if (found != null) {
                    return found;
                }
            }
            return null;
        }

        private Scored first(Set<Scored> picked, Predicate<Scored> condition) {
            return ranked.stream().filter(scored -> !picked.contains(scored)).filter(condition).findFirst().orElse(null);
        }
    }

    /** 관광지 하나의 태그와 점수. 관광지마다 한 번만 만든다 (Attraction 은 객체 자체로 비교된다). */
    private record Scored(Attraction attraction, List<InterestTag> tags, double score, boolean matchesAll) {

        static Scored of(Attraction attraction, List<AnonymousPreference> preferences) {
            List<InterestTag> tags = InterestTag.fromCsv(attraction.getInterestTags());
            double[] matches = preferences.stream().mapToDouble(preference -> match(tags, preference)).toArray();
            double average = 0;
            double minimum = Double.MAX_VALUE;
            for (double match : matches) {
                average += match / matches.length;
                minimum = Math.min(minimum, match);
            }
            return new Scored(attraction, tags, average + minimum, minimum > 0);
        }

        /** 개인 일치도: 그 사람이 고른 태그 중 관광지 태그와 겹치는 비율. */
        private static double match(List<InterestTag> tags, AnonymousPreference preference) {
            long overlap = preference.interestTags().stream().filter(tags::contains).count();
            return (double) overlap / preference.interestTags().size();
        }

        boolean matches(AnonymousPreference preference) {
            return preference.interestTags().stream().anyMatch(tags::contains);
        }
    }
}
