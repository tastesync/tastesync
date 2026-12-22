package com.ssafy.tastesync.model.service.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.config.AiProperties;
import com.ssafy.tastesync.model.dao.AttractionDao;
import com.ssafy.tastesync.model.dao.TripItemDao;
import com.ssafy.tastesync.model.dao.TripPreferenceDao;
import com.ssafy.tastesync.model.dto.Attraction;
import com.ssafy.tastesync.model.dto.Trip;
import com.ssafy.tastesync.model.dto.TripItem;
import com.ssafy.tastesync.model.dto.enums.InterestTag;
import com.ssafy.tastesync.model.service.ai.dto.AnonymousPreference;
import com.ssafy.tastesync.model.service.ai.dto.Candidate;
import com.ssafy.tastesync.model.service.ai.dto.CandidateSet;
import com.ssafy.tastesync.model.service.ai.dto.Region;
import com.ssafy.tastesync.model.service.ai.dto.StartPoint;

import lombok.RequiredArgsConstructor;

/**
 * AI 후보 선정 (설계 그림 3-21, 명세 F08 2번).
 * 여행 지역의 시범 데이터 관광지(체류 시간과 태그가 있는 행)에서 참여자 관심 분야로 candidateLimit(30)곳을 고른다.
 * 이 여행의 다른 일차에 이미 있는 관광지는 뺀다 (같은 장소를 여러 날 추천하지 않게). 대안을 받는 일차의 항목은 확정하면
 * 통째로 바뀌므로 빼지 않는다. 남은 곳이 minCandidates(5)곳 미만이면 I006 이다.
 * <p>
 * <b>지역 먼저</b>: 하루 동선이 섬 반대편까지 늘어지지 않도록, 후보를 고르기 전에 서버가 지역(반경 areaRadiusKm)을
 * 두 곳 정하고 지역마다 candidateLimit 의 절반씩 고른다. 대안 1은 지역 A, 대안 2는 지역 B 에서만 고르게 한다
 * (BasicAiPlanService 가 확인). 예전에는 섬 전체에서 고른 뒤 AI 에게 가까운 곳끼리 고르라고만 해서 먼 장소가 섞였다.
 * <ul>
 *   <li>지역 기준점: 점수 순(동점은 무작위)으로 보며, 반경 안에 누군가의 관심 분야와 겹치는 곳이
 *       {@link #MIN_AREA_MATCHES}곳 이상이고 참여자마다 자기 관심 분야와 겹치는 곳이 {@link #MIN_MEMBER_MATCHES}곳
 *       이상인 첫 장소. 전체에 그만큼 없는 참여자는 전체에 있는 만큼만 요구한다</li>
 *   <li>지역 B 기준점은 A 에서 반경의 2배 이상 떨어진 곳(두 지역이 겹치지 않게). 없으면 반경만큼 떨어진 곳</li>
 *   <li>반경 areaRadiusKm(7)에서 못 찾으면 areaMaxRadiusKm(10)로 넓힌다. 두 지역을 못 만들면 한 지역에서
 *       candidateLimit 곳을 고르고, 한 지역도 못 만들면 예전처럼 전체에서 고른다 (둘 다 지역 표시 없음)</li>
 *   <li>좌표가 없는 관광지는 지역에 들지 않는다. 반경 설정이 0 이하이면 지역을 나누지 않는다</li>
 * </ul>
 * <b>출발지</b>: 방장이 출발지(숙소 등)를 고르면 기준점을 출발지로 고정하고, 반경 7km → 10km 안에서 같은 조건
 * (겹치는 곳 12곳, 참여자마다 2곳)을 만족하는 첫 반경의 관광지에서 candidateLimit 곳을 고른다. 두 대안은 같은 지역에서
 * 나오므로 지역 표시는 없다. 조건을 만족하지 못하면(바다 위, 제주 밖, 장소가 드문 곳) 출발지 없이 고르고
 * startApplied 가 false 다.
 * 점수 (평균 일치도 + 최소 개인 일치도, 0 ~ 2)
 * <ul>
 *   <li>개인 일치도: 그 사람이 고른 태그 중 관광지 태그와 겹치는 비율 (0 ~ 1)</li>
 *   <li>동점이면 무작위 순서</li>
 * </ul>
 * 지역 안에서 고르는 순서 (한 사람 취향이나 한 태그로 쏠리지 않게)
 * <ol>
 *   <li>모두 만족: 참여자 전원과 태그가 하나 이상 겹치는 곳. 최대 고를 수의 절반까지,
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

    /** 지역 하나에 있어야 하는, 누군가의 관심 분야와 겹치는 관광지 수. */
    static final int MIN_AREA_MATCHES = 12;
    /** 지역 하나에 있어야 하는, 참여자마다 자기 관심 분야와 겹치는 관광지 수. */
    static final int MIN_MEMBER_MATCHES = 2;
    /** 지역 이름. 대안 1은 A, 대안 2는 B 에서 고른다. */
    static final List<String> REGION_NAMES = List.of("A", "B");

    private static final double KM_PER_DEGREE = 111.32;

    private final AttractionDao attractionDao;
    private final TripPreferenceDao tripPreferenceDao;
    private final TripItemDao tripItemDao;
    private final AiProperties properties;

    /**
     * @param dayId 대안을 받는 일차. 다른 일차에 있는 관광지는 후보에서 뺀다
     * @param start 출발지. null 이면 지역 두 곳을 서버가 정한다
     */
    public CandidateSet select(Trip trip, Long dayId, StartPoint start) {
        Set<Long> onOtherDays = attractionsOnOtherDays(trip.getTripId(), dayId);
        List<Attraction> pool = attractionDao.findTagged(trip.getSidoCode()).stream()
                .filter(attraction -> !onOtherDays.contains(attraction.getAttractionNo()))
                .collect(Collectors.toCollection(ArrayList::new));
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
        double cosLatitude = Math.cos(Math.toRadians(pool.stream()
                .filter(attraction -> attraction.getLatitude() != null)
                .mapToDouble(attraction -> attraction.getLatitude().doubleValue())
                .average().orElse(0)));
        List<Scored> ranked = pool.stream()
                .map(attraction -> Scored.of(attraction, preferences, cosLatitude))
                .sorted(Comparator.comparingDouble(Scored::score).reversed())
                .toList();

        int limit = properties.candidateLimit();
        List<Scored> aroundStart = areaAroundStart(ranked, preferences, start, cosLatitude);
        if (aroundStart != null) {
            List<Candidate> candidates = pick(aroundStart, preferences, limit).stream()
                    .map(scored -> Candidate.from(scored.attraction()))
                    .toList();
            return new CandidateSet(candidates, preferences, List.of(), true);
        }

        List<Area> areas = chooseAreas(ranked, preferences);
        if (areas.size() < REGION_NAMES.size()) {
            List<Scored> scope = areas.isEmpty() ? ranked : areas.getFirst().members();
            List<Candidate> candidates = pick(scope, preferences, limit).stream()
                    .map(scored -> Candidate.from(scored.attraction()))
                    .toList();
            return new CandidateSet(candidates, preferences);
        }

        List<Candidate> candidates = new ArrayList<>();
        List<Region> regions = new ArrayList<>();
        Set<Scored> used = new HashSet<>();
        for (int i = 0; i < areas.size(); i++) {
            String name = REGION_NAMES.get(i);
            int share = i == 0 ? limit / areas.size() : limit - limit / areas.size();
            List<Scored> members = areas.get(i).members().stream().filter(scored -> !used.contains(scored)).toList();
            Set<Scored> picked = pick(members, preferences, share);
            used.addAll(picked);
            picked.forEach(scored -> candidates.add(Candidate.from(scored.attraction()).withRegion(name)));
            regions.add(new Region(name, picked.size()));
        }
        return new CandidateSet(candidates, preferences, regions);
    }

    /** 이 여행의 dayId 가 아닌 일차에 있는 관광지 번호. 직접 추가한 항목(번호 없음)은 뺀다. */
    private Set<Long> attractionsOnOtherDays(Long tripId, Long dayId) {
        return tripItemDao.findByTripId(tripId).stream()
                .filter(item -> !item.getDayId().equals(dayId))
                .map(TripItem::getAttractionNo)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }

    /** 지역 안(또는 전체)의 점수 순 목록에서 limit 곳을 고른다. 순서는 클래스 설명의 1~3단계. */
    private static Set<Scored> pick(List<Scored> ranked, List<AnonymousPreference> preferences, int limit) {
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
        return picked;
    }

    /**
     * 지역을 최대 두 곳 정한다. 반경을 넓혀 가며 두 지역을 만들 수 있는 첫 반경을 쓰고,
     * 끝내 두 지역이 안 되면 처음 찾은 한 지역, 그것도 없으면 빈 목록이다.
     */
    private List<Area> chooseAreas(List<Scored> ranked, List<AnonymousPreference> preferences) {
        List<Double> radii = radii();
        if (radii.isEmpty()) {
            return List.of();
        }
        int[] required = requiredMemberMatches(ranked, preferences);
        Area single = null;
        for (double radius : radii) {
            Area first = findArea(ranked, preferences, required, radius, null, 0);
            if (first == null) {
                continue;
            }
            Area second = findArea(ranked, preferences, required, radius, first, radius * 2);
            if (second == null) {
                second = findArea(ranked, preferences, required, radius, first, radius);
            }
            if (second != null) {
                return List.of(first, second);
            }
            if (single == null) {
                single = first;
            }
        }
        return single == null ? List.of() : List.of(single);
    }

    /**
     * 출발지 반경 안의 관광지(점수 순). 반경을 넓혀 가며 조건을 만족하는 첫 반경을 쓴다.
     * 출발지가 없거나 좌표가 비었거나 어느 반경에서도 조건을 못 맞추면 null.
     */
    private List<Scored> areaAroundStart(List<Scored> ranked, List<AnonymousPreference> preferences,
                                         StartPoint start, double cosLatitude) {
        if (start == null || start.latitude() == null || start.longitude() == null) {
            return null;
        }
        double xKm = start.longitude().doubleValue() * cosLatitude * KM_PER_DEGREE;
        double yKm = start.latitude().doubleValue() * KM_PER_DEGREE;
        int[] required = requiredMemberMatches(ranked, preferences);
        for (double radius : radii()) {
            List<Scored> members = ranked.stream()
                    .filter(Scored::located)
                    .filter(scored -> scored.distanceKm(xKm, yKm) <= radius)
                    .toList();
            if (qualifies(members, preferences, required)) {
                return members;
            }
        }
        return null;
    }

    /** 넓혀 볼 반경 목록 (areaRadiusKm, areaMaxRadiusKm). 반경 설정이 0 이하이면 빈 목록. */
    private List<Double> radii() {
        double first = properties.areaRadiusKm();
        if (first <= 0) {
            return List.of();
        }
        return properties.areaMaxRadiusKm() > first ? List.of(first, properties.areaMaxRadiusKm()) : List.of(first);
    }

    /** 참여자마다 지역에 있어야 하는 관광지 수: MIN_MEMBER_MATCHES 와 전체에 있는 수 중 작은 값. */
    private static int[] requiredMemberMatches(List<Scored> ranked, List<AnonymousPreference> preferences) {
        int[] required = new int[preferences.size()];
        for (int i = 0; i < preferences.size(); i++) {
            AnonymousPreference preference = preferences.get(i);
            long inPool = ranked.stream().filter(Scored::located).filter(scored -> scored.matches(preference)).count();
            required[i] = (int) Math.min(MIN_MEMBER_MATCHES, inPool);
        }
        return required;
    }

    /**
     * 점수 순으로 기준점 후보를 보며 조건에 맞는 첫 지역을 돌려준다. awayFrom 이 있으면 그 기준점에서
     * minDistanceKm 이상 떨어진 기준점만 본다. 없으면 null.
     */
    private static Area findArea(List<Scored> ranked, List<AnonymousPreference> preferences, int[] required,
                                 double radiusKm, Area awayFrom, double minDistanceKm) {
        for (Scored anchor : ranked) {
            if (!anchor.located() || anchor.score() <= 0) {
                continue;
            }
            if (awayFrom != null && anchor.distanceKm(awayFrom.anchor()) < minDistanceKm) {
                continue;
            }
            List<Scored> members = ranked.stream()
                    .filter(Scored::located)
                    .filter(scored -> anchor.distanceKm(scored) <= radiusKm)
                    .toList();
            if (qualifies(members, preferences, required)) {
                return new Area(anchor, members);
            }
        }
        return null;
    }

    private static boolean qualifies(List<Scored> members, List<AnonymousPreference> preferences, int[] required) {
        if (members.stream().filter(scored -> scored.score() > 0).count() < MIN_AREA_MATCHES) {
            return false;
        }
        for (int i = 0; i < preferences.size(); i++) {
            AnonymousPreference preference = preferences.get(i);
            if (members.stream().filter(scored -> scored.matches(preference)).count() < required[i]) {
                return false;
            }
        }
        return true;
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

    /** 기준점과 반경 안의 관광지(점수 순). */
    private record Area(Scored anchor, List<Scored> members) {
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

    /**
     * 관광지 하나의 태그와 점수. 관광지마다 한 번만 만든다 (Attraction 은 객체 자체로 비교된다).
     * xKm·yKm 은 거리 비교용 평면 좌표(km)다. 경도는 cos(평균 위도)를 곱해 km 비율을 맞춘다. 좌표가 없으면 located 가 false.
     */
    private record Scored(Attraction attraction, List<InterestTag> tags, double score, boolean matchesAll,
                          boolean located, double xKm, double yKm) {

        static Scored of(Attraction attraction, List<AnonymousPreference> preferences, double cosLatitude) {
            List<InterestTag> tags = InterestTag.fromCsv(attraction.getInterestTags());
            double[] matches = preferences.stream().mapToDouble(preference -> match(tags, preference)).toArray();
            double average = 0;
            double minimum = Double.MAX_VALUE;
            for (double match : matches) {
                average += match / matches.length;
                minimum = Math.min(minimum, match);
            }
            boolean located = attraction.getLatitude() != null && attraction.getLongitude() != null;
            double xKm = located ? attraction.getLongitude().doubleValue() * cosLatitude * KM_PER_DEGREE : 0;
            double yKm = located ? attraction.getLatitude().doubleValue() * KM_PER_DEGREE : 0;
            return new Scored(attraction, tags, average + minimum, minimum > 0, located, xKm, yKm);
        }

        /** 개인 일치도: 그 사람이 고른 태그 중 관광지 태그와 겹치는 비율. */
        private static double match(List<InterestTag> tags, AnonymousPreference preference) {
            long overlap = preference.interestTags().stream().filter(tags::contains).count();
            return (double) overlap / preference.interestTags().size();
        }

        boolean matches(AnonymousPreference preference) {
            return preference.interestTags().stream().anyMatch(tags::contains);
        }

        /** 직선거리(km). 수 km 범위라 평면 근사로 충분하다. */
        double distanceKm(Scored other) {
            return distanceKm(other.xKm, other.yKm);
        }

        double distanceKm(double otherXKm, double otherYKm) {
            return Math.hypot(xKm - otherXKm, yKm - otherYKm);
        }
    }
}
