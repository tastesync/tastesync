package com.ssafy.tastesync.model.service.ai;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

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
 * 여행 지역의 시범 데이터 관광지(체류 시간과 태그가 있는 행)에서 참여자 관심 분야와의
 * 평균 일치도와 최소 개인 일치도로 순위를 매겨 상위 candidateLimit(30)곳을 고른다.
 * 시범 데이터가 minCandidates(5)곳 미만이면 I006 이다.
 * <p>
 * 점수 (회의 M5, 임시 결정)
 * <ul>
 *   <li>개인 일치도: 관광지 태그와 그 사람의 관심 분야가 하나라도 겹치면 1, 아니면 0</li>
 *   <li>점수 = 평균 일치도 + 최소 개인 일치도 (0 ~ 2)</li>
 *   <li>동점이면 무작위 순서</li>
 * </ul>
 * 선호를 입력하지 않은 참여자는 계산과 AI 전송에서 뺀다. 아무도 입력하지 않았으면 무난한 기본 선호
 * {@link #DEFAULT_PREFERENCE} 한 사람분으로 점수를 매기고, AI 에도 그 선호를 보낸다 (회의 M6, 12-15 변경).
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
        List<Candidate> candidates = pool.stream()
                .map(attraction -> new Scored(attraction, score(attraction, preferences)))
                .sorted(Comparator.comparingDouble(Scored::score).reversed())
                .limit(properties.candidateLimit())
                .map(scored -> Candidate.from(scored.attraction()))
                .toList();
        return new CandidateSet(candidates, preferences);
    }

    /** 평균 일치도 + 최소 개인 일치도. */
    private double score(Attraction attraction, List<AnonymousPreference> preferences) {
        List<InterestTag> tags = InterestTag.fromCsv(attraction.getInterestTags());
        int[] matches = preferences.stream()
                .mapToInt(preference -> preference.interestTags().stream().anyMatch(tags::contains) ? 1 : 0)
                .toArray();
        double average = (double) Arrays.stream(matches).sum() / matches.length;
        int minimum = Arrays.stream(matches).min().orElse(0);
        return average + minimum;
    }

    private record Scored(Attraction attraction, double score) {
    }
}
