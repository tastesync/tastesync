package com.ssafy.tastesync.model.service.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.config.AiProperties;
import com.ssafy.tastesync.model.dao.AttractionDao;
import com.ssafy.tastesync.model.dao.TripPreferenceDao;
import com.ssafy.tastesync.model.dto.Attraction;
import com.ssafy.tastesync.model.dto.MemberPreferenceRow;
import com.ssafy.tastesync.model.dto.Trip;
import com.ssafy.tastesync.model.dto.enums.InterestTag;
import com.ssafy.tastesync.model.service.ai.dto.AnonymousPreference;
import com.ssafy.tastesync.model.service.ai.dto.Candidate;
import com.ssafy.tastesync.model.service.ai.dto.CandidateSet;

/**
 * 점수 = 평균 일치도 + 최소 개인 일치도 (개인 일치도는 겹치면 1, 아니면 0). 동점은 무작위라서
 * 순서를 확인하는 테스트는 점수가 모두 다르거나, 동점끼리는 집합으로만 확인한다.
 */
class CandidateSelectorTest {

    private static final Long TRIP_ID = 10L;
    private static final int JEJU = 39;

    private final AttractionDao attractionDao = mock(AttractionDao.class);
    private final TripPreferenceDao tripPreferenceDao = mock(TripPreferenceDao.class);

    private CandidateSelector selector(int candidateLimit) {
        AiProperties properties = new AiProperties(20, 30, 1, candidateLimit, 5, null, null, null);
        return new CandidateSelector(attractionDao, tripPreferenceDao, properties);
    }

    @Test
    void select_ranksByAverageAndMinimumMatch() {
        // 참여자: [SEA, CAFE], [SEA], [NATURE]
        givenPreferences("SEA,CAFE", "SEA", "NATURE");
        givenPool(
                attraction(1L, "HISTORY"),          // 0,0,0 → 0
                attraction(2L, "SEA,NATURE"),       // 1,1,1 → 1 + 1 = 2
                attraction(3L, "NATURE"),           // 0,0,1 → 0.33
                attraction(4L, "SEA"),              // 1,1,0 → 0.67
                attraction(5L, "CAFE"),             // 1,0,0 → 0.33
                attraction(6L, "SHOPPING"));        // 0

        List<Long> order = selector(30).select(trip()).candidates().stream().map(Candidate::attractionNo).toList();

        assertThat(order).hasSize(6);
        assertThat(order.subList(0, 2)).containsExactly(2L, 4L);
        assertThat(order.subList(2, 4)).containsExactlyInAnyOrder(3L, 5L);
        assertThat(order.subList(4, 6)).containsExactlyInAnyOrder(1L, 6L);
    }

    @Test
    void select_overLimit_keepsTopScores() {
        givenPreferences("SEA");
        givenPool(attraction(1L, "SEA"), attraction(2L, "SEA,CAFE"), attraction(3L, "NATURE"),
                attraction(4L, "HISTORY"), attraction(5L, "CAFE"), attraction(6L, "SEA,NATURE"));

        List<Long> top = selector(3).select(trip()).candidates().stream().map(Candidate::attractionNo).toList();

        assertThat(top).containsExactlyInAnyOrder(1L, 2L, 6L);
    }

    @Test
    void select_membersWithoutPreference_excluded() {
        givenPreferences("SEA", null, "");
        givenPool(attraction(1L, "SEA"), attraction(2L, "NATURE"), attraction(3L, "CAFE"),
                attraction(4L, "HISTORY"), attraction(5L, "SHOPPING"));

        CandidateSet result = selector(30).select(trip());

        assertThat(result.preferences()).containsExactly(new AnonymousPreference(List.of(InterestTag.SEA)));
        // 입력한 1명만 보므로 SEA 관광지는 평균 1 + 최소 1 = 2점으로 맨 앞
        assertThat(result.candidates().getFirst().attractionNo()).isEqualTo(1L);
    }

    @Test
    void select_nobodySubmitted_usesDefaultPreference() {
        // 기본 선호: 자연, 바다, 맛집, 카페
        givenPreferences(null, null);
        givenPool(attraction(1L, "HISTORY"), attraction(2L, "SEA"), attraction(3L, "SHOPPING"),
                attraction(4L, "CAFE"), attraction(5L, "NIGHT_VIEW"), attraction(6L, "LEPORTS"));

        CandidateSet result = selector(2).select(trip());

        assertThat(result.preferences()).containsExactly(CandidateSelector.DEFAULT_PREFERENCE);
        assertThat(result.candidates()).extracting(Candidate::attractionNo).containsExactlyInAnyOrder(2L, 4L);
    }

    @Test
    void select_poolBelowMinimum_throwsI006() {
        givenPreferences("SEA");
        givenPool(attraction(1L, "SEA"), attraction(2L, "SEA"), attraction(3L, "SEA"), attraction(4L, "SEA"));

        assertThatThrownBy(() -> selector(30).select(trip()))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getResCode()).isEqualTo(ResCode.I006));
    }

    @Test
    void select_poolExactlyMinimum_ok() {
        givenPreferences("SEA");
        givenPool(attraction(1L, "SEA"), attraction(2L, "SEA"), attraction(3L, "SEA"), attraction(4L, "SEA"),
                attraction(5L, "SEA"));

        assertThat(selector(30).select(trip()).candidates()).hasSize(5);
    }

    @Test
    void select_candidateCarriesAttractionValues() {
        givenPreferences("SEA");
        List<Attraction> pool = new ArrayList<>();
        for (long no = 1; no <= 5; no++) {
            pool.add(attraction(no, "NATURE"));
        }
        Attraction sea = attraction(9L, "SEA,NIGHT_VIEW");
        pool.add(sea);
        given(attractionDao.findTagged(JEJU)).willReturn(pool);

        Candidate first = selector(30).select(trip()).candidates().getFirst();

        assertThat(first).isEqualTo(new Candidate(9L, "장소9", List.of(InterestTag.SEA, InterestTag.NIGHT_VIEW),
                90, 5000, new BigDecimal("33.4996"), new BigDecimal("126.5312")));
    }

    private void givenPreferences(String... csvs) {
        List<MemberPreferenceRow> rows = new ArrayList<>();
        long mno = 1;
        for (String csv : csvs) {
            MemberPreferenceRow row = new MemberPreferenceRow();
            row.setMno(mno);
            row.setName("회원" + mno++);
            row.setInterestTags(csv);
            rows.add(row);
        }
        given(tripPreferenceDao.findByMembers(TRIP_ID)).willReturn(rows);
    }

    private void givenPool(Attraction... attractions) {
        given(attractionDao.findTagged(JEJU)).willReturn(List.of(attractions));
    }

    private static Trip trip() {
        Trip trip = new Trip();
        trip.setTripId(TRIP_ID);
        trip.setSidoCode(JEJU);
        return trip;
    }

    private static Attraction attraction(Long no, String tags) {
        Attraction attraction = new Attraction();
        attraction.setAttractionNo(no);
        attraction.setTitle("장소" + no);
        attraction.setSidoCode(JEJU);
        attraction.setInterestTags(tags);
        attraction.setDefaultStayMinutes(90);
        attraction.setEstimatedCost(5000);
        attraction.setLatitude(new BigDecimal("33.4996"));
        attraction.setLongitude(new BigDecimal("126.5312"));
        return attraction;
    }
}
