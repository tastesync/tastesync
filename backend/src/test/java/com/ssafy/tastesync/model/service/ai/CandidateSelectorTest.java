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
import com.ssafy.tastesync.model.dao.TripItemDao;
import com.ssafy.tastesync.model.dao.TripPreferenceDao;
import com.ssafy.tastesync.model.dto.Attraction;
import com.ssafy.tastesync.model.dto.MemberPreferenceRow;
import com.ssafy.tastesync.model.dto.Trip;
import com.ssafy.tastesync.model.dto.TripItem;
import com.ssafy.tastesync.model.dto.enums.InterestTag;
import com.ssafy.tastesync.model.service.ai.dto.AnonymousPreference;
import com.ssafy.tastesync.model.service.ai.dto.Candidate;
import com.ssafy.tastesync.model.service.ai.dto.CandidateSet;
import com.ssafy.tastesync.model.service.ai.dto.Region;
import com.ssafy.tastesync.model.service.ai.dto.StartPoint;

/**
 * 점수 = 평균 일치도 + 최소 개인 일치도 (개인 일치도는 그 사람 태그 중 겹치는 비율). 동점은 무작위라서
 * 순서를 확인하는 테스트는 점수가 모두 다르거나, 동점끼리는 집합으로만 확인한다.
 * 고르는 순서: 모두 만족(최대 절반) → 일부만 만족하는 곳을 사람별로 고르게 → 나머지.
 */
class CandidateSelectorTest {

    private static final Long TRIP_ID = 10L;
    private static final Long DAY_ID = 100L;
    private static final int JEJU = 39;

    private final AttractionDao attractionDao = mock(AttractionDao.class);
    private final TripPreferenceDao tripPreferenceDao = mock(TripPreferenceDao.class);
    private final TripItemDao tripItemDao = mock(TripItemDao.class);

    /** 지역을 나누지 않는 선택기 (반경 0). 고르는 순서 테스트용. */
    private CandidateSelector selector(int candidateLimit) {
        AiProperties properties = new AiProperties(20, 30, 1, candidateLimit, 5, null, null, null, 0, 0);
        return new CandidateSelector(attractionDao, tripPreferenceDao, tripItemDao, properties);
    }

    /** 운영 설정과 같은 반경 7km, 최대 10km 선택기. */
    private CandidateSelector areaSelector() {
        AiProperties properties = new AiProperties(20, 30, 1, 30, 5, null, null, null, 7, 10);
        return new CandidateSelector(attractionDao, tripPreferenceDao, tripItemDao, properties);
    }

    // 지역 테스트용 무리 중심. 서쪽-동쪽 약 56km, 남쪽은 두 곳에서 약 33km
    private static final double[] WEST = {33.40, 126.25};
    private static final double[] EAST = {33.45, 126.85};
    private static final double[] SOUTH = {33.25, 126.55};

    @Test
    void select_twoClusters_eachOptionRegionFromOneCluster() {
        givenPreferences("SEA");
        List<Attraction> pool = new ArrayList<>();
        pool.addAll(cluster(1, 20, "SEA", WEST));
        pool.addAll(cluster(101, 20, "SEA", EAST));
        given(attractionDao.findTagged(JEJU)).willReturn(pool);

        CandidateSet result = areaSelector().select(trip(), DAY_ID, null);

        assertThat(result.regions()).containsExactly(new Region("A", 15), new Region("B", 15));
        assertThat(result.candidates()).hasSize(30);
        for (String region : List.of("A", "B")) {
            List<Candidate> inRegion = inRegion(result, region);
            assertThat(inRegion).hasSize(15);
            // 한 지역의 후보는 모두 같은 무리 (번호 1~20 이 서쪽, 101~120 이 동쪽)
            assertThat(inRegion.stream().map(c -> c.attractionNo() < 100).distinct()).hasSize(1);
            assertThat(maxDistanceKm(inRegion)).isLessThanOrEqualTo(14);
        }
    }

    @Test
    void select_farOutlier_neverInCandidates() {
        // 추자도처럼 본섬에서 40km 넘게 떨어진 곳은 기준점도 되지 못하고 반경에도 들지 않는다
        givenPreferences("SEA");
        List<Attraction> pool = new ArrayList<>();
        pool.addAll(cluster(1, 20, "SEA", WEST));
        pool.addAll(cluster(101, 20, "SEA", EAST));
        pool.addAll(cluster(901, 3, "SEA", new double[] {33.96, 126.30}));
        given(attractionDao.findTagged(JEJU)).willReturn(pool);

        CandidateSet result = areaSelector().select(trip(), DAY_ID, null);

        assertThat(result.candidates()).extracting(Candidate::attractionNo).noneMatch(no -> no > 900);
    }

    @Test
    void select_sparseCluster_widensRadius() {
        // 1.5km 간격으로 12곳씩 늘어선 두 줄: 7km 안에는 12곳이 안 되고 10km 안에는 12곳이 다 든다
        givenPreferences("SEA");
        List<Attraction> pool = new ArrayList<>();
        pool.addAll(line(1, 12, "SEA", WEST));
        pool.addAll(line(101, 12, "SEA", EAST));
        given(attractionDao.findTagged(JEJU)).willReturn(pool);

        CandidateSet result = areaSelector().select(trip(), DAY_ID, null);

        assertThat(result.regions()).containsExactly(new Region("A", 12), new Region("B", 12));
        assertThat(maxDistanceKm(inRegion(result, "A"))).isLessThanOrEqualTo(20);
        assertThat(maxDistanceKm(inRegion(result, "B"))).isLessThanOrEqualTo(20);
    }

    @Test
    void select_onlyOneCluster_singleAreaWithoutRegions() {
        // 동쪽은 맞는 곳이 3곳뿐이라 지역이 못 된다. 서쪽 한 지역에서 고르고 지역 표시는 없다
        givenPreferences("SEA");
        List<Attraction> pool = new ArrayList<>();
        pool.addAll(cluster(1, 20, "SEA", WEST));
        pool.addAll(cluster(101, 3, "SEA", EAST));
        given(attractionDao.findTagged(JEJU)).willReturn(pool);

        CandidateSet result = areaSelector().select(trip(), DAY_ID, null);

        assertThat(result.regions()).isEmpty();
        assertThat(result.candidates()).hasSize(20)
                .allSatisfy(candidate -> assertThat(candidate.region()).isNull())
                .extracting(Candidate::attractionNo).allMatch(no -> no < 100);
    }

    @Test
    void select_areaMustCoverEveryMember() {
        // 서쪽에는 역사 장소가 없어 2번째 참여자 몫이 없다. 지역은 역사 장소가 있는 동쪽·남쪽으로 정한다
        givenPreferences("SEA", "HISTORY");
        List<Attraction> pool = new ArrayList<>();
        pool.addAll(cluster(1, 20, "SEA", WEST));
        pool.addAll(cluster(101, 15, "SEA", EAST));
        pool.addAll(cluster(151, 3, "HISTORY", new double[] {EAST[0] + 0.01, EAST[1]}));
        pool.addAll(cluster(201, 15, "SEA", SOUTH));
        pool.addAll(cluster(251, 3, "HISTORY", new double[] {SOUTH[0] + 0.01, SOUTH[1]}));
        given(attractionDao.findTagged(JEJU)).willReturn(pool);

        CandidateSet result = areaSelector().select(trip(), DAY_ID, null);

        assertThat(result.regions()).hasSize(2);
        assertThat(result.candidates()).extracting(Candidate::attractionNo).allMatch(no -> no > 100);
        for (String region : List.of("A", "B")) {
            assertThat(inRegion(result, region)).anyMatch(c -> c.interestTags().contains(InterestTag.HISTORY));
        }
    }

    @Test
    void select_smallPool_fallsBackToWholePool() {
        // 어디에도 12곳이 안 모이면 예전처럼 전체에서 고른다
        givenPreferences("SEA");
        List<Attraction> pool = new ArrayList<>();
        pool.addAll(cluster(1, 5, "SEA", WEST));
        pool.addAll(cluster(101, 5, "SEA", EAST));
        given(attractionDao.findTagged(JEJU)).willReturn(pool);

        CandidateSet result = areaSelector().select(trip(), DAY_ID, null);

        assertThat(result.regions()).isEmpty();
        assertThat(result.candidates()).hasSize(10);
    }

    @Test
    void select_commonFirstThenEachMemberInTurn() {
        // 참여자: [SEA, CAFE], [SEA], [NATURE]
        givenPreferences("SEA,CAFE", "SEA", "NATURE");
        givenPool(
                attraction(1L, "HISTORY"),          // 아무와도 안 겹침
                attraction(2L, "SEA,NATURE"),       // 모두 만족
                attraction(3L, "NATURE"),           // 3번째 사람만
                attraction(4L, "SEA"),              // 1·2번째 사람
                attraction(5L, "CAFE"),             // 1번째 사람만
                attraction(6L, "SHOPPING"));        // 아무와도 안 겹침

        List<Long> order = selector(30).select(trip(), DAY_ID, null).candidates().stream().map(Candidate::attractionNo).toList();

        // 모두 만족 → 1번째 사람(SEA) → 3번째 사람 → 1번째 사람(CAFE) → 나머지
        assertThat(order).hasSize(6);
        assertThat(order.subList(0, 4)).containsExactly(2L, 4L, 3L, 5L);
        assertThat(order.subList(4, 6)).containsExactlyInAnyOrder(1L, 6L);
    }

    @Test
    void select_threeMembers_commonHalfThenFiveEach() {
        // 사용자 예: 모두 만족 15곳, 나머지는 사람마다 자기 태그로 5곳씩
        givenPreferences("SEA", "HISTORY", "NATURE");
        List<Attraction> pool = new ArrayList<>();
        pool.addAll(attractions(1, 20, "SEA,HISTORY,NATURE"));
        pool.addAll(attractions(101, 10, "SEA"));
        pool.addAll(attractions(201, 10, "HISTORY"));
        pool.addAll(attractions(301, 10, "NATURE"));
        given(attractionDao.findTagged(JEJU)).willReturn(pool);

        List<Candidate> candidates = selector(30).select(trip(), DAY_ID, null).candidates();

        assertThat(candidates).hasSize(30);
        assertThat(countExactTags(candidates, "SEA,HISTORY,NATURE")).isEqualTo(15);
        assertThat(countExactTags(candidates, "SEA")).isEqualTo(5);
        assertThat(countExactTags(candidates, "HISTORY")).isEqualTo(5);
        assertThat(countExactTags(candidates, "NATURE")).isEqualTo(5);
    }

    @Test
    void select_sharedTagAbundant_doesNotFillAllSlots() {
        // A[SEA, CAFE], B[CAFE, HISTORY]: 카페는 모두 만족이라 예전에는 30곳이 카페로 찼다
        givenPreferences("SEA,CAFE", "CAFE,HISTORY");
        List<Attraction> pool = new ArrayList<>();
        pool.addAll(attractions(1, 40, "CAFE"));
        pool.addAll(attractions(101, 10, "SEA"));
        pool.addAll(attractions(201, 10, "HISTORY"));
        given(attractionDao.findTagged(JEJU)).willReturn(pool);

        List<Candidate> candidates = selector(30).select(trip(), DAY_ID, null).candidates();

        assertThat(candidates).hasSize(30);
        assertThat(countExactTags(candidates, "CAFE")).isEqualTo(15);
        assertThat(countExactTags(candidates, "SEA")).isGreaterThanOrEqualTo(7);
        assertThat(countExactTags(candidates, "HISTORY")).isGreaterThanOrEqualTo(7);
    }

    @Test
    void select_memberRunsOut_othersTakeTheRest() {
        // B 의 역사 장소가 2곳뿐이면 남는 자리는 A 쪽과 나머지로 채운다
        givenPreferences("SEA", "HISTORY");
        List<Attraction> pool = new ArrayList<>();
        pool.addAll(attractions(1, 20, "SEA"));
        pool.addAll(attractions(101, 2, "HISTORY"));
        pool.addAll(attractions(201, 20, "SHOPPING"));
        given(attractionDao.findTagged(JEJU)).willReturn(pool);

        List<Candidate> candidates = selector(30).select(trip(), DAY_ID, null).candidates();

        assertThat(candidates).hasSize(30);
        assertThat(countExactTags(candidates, "HISTORY")).isEqualTo(2);
        assertThat(countExactTags(candidates, "SEA")).isEqualTo(20);
    }

    @Test
    void select_singleMember_rotatesOwnTags() {
        // 한 사람이 [CAFE, NIGHT_VIEW]: 카페가 많아도 야경을 번갈아 넣는다
        givenPreferences("CAFE,NIGHT_VIEW");
        List<Attraction> pool = new ArrayList<>();
        pool.addAll(attractions(1, 50, "CAFE"));
        pool.addAll(attractions(101, 5, "NIGHT_VIEW"));
        given(attractionDao.findTagged(JEJU)).willReturn(pool);

        List<Candidate> candidates = selector(10).select(trip(), DAY_ID, null).candidates();

        // 점수 순이면 야경은 거의 안 들어온다. 번갈아 고르므로 10곳 중 4곳 이상이다
        assertThat(candidates).hasSize(10);
        assertThat(countExactTags(candidates, "NIGHT_VIEW")).isGreaterThanOrEqualTo(4);
    }

    @Test
    void select_scoresByMatchRatio() {
        // 한 사람이 [SEA, CAFE]: 둘 다 겹치는 곳(2점)이 하나만 겹치는 곳(1점)보다 먼저다
        givenPreferences("SEA,CAFE");
        givenPool(attraction(1L, "SEA"), attraction(2L, "SEA,CAFE"), attraction(3L, "HISTORY"),
                attraction(4L, "NATURE"), attraction(5L, "SHOPPING"));

        assertThat(selector(30).select(trip(), DAY_ID, null).candidates().getFirst().attractionNo()).isEqualTo(2L);
    }

    @Test
    void select_overLimit_keepsTopScores() {
        givenPreferences("SEA");
        givenPool(attraction(1L, "SEA"), attraction(2L, "SEA,CAFE"), attraction(3L, "NATURE"),
                attraction(4L, "HISTORY"), attraction(5L, "CAFE"), attraction(6L, "SEA,NATURE"));

        List<Long> top = selector(3).select(trip(), DAY_ID, null).candidates().stream().map(Candidate::attractionNo).toList();

        assertThat(top).containsExactlyInAnyOrder(1L, 2L, 6L);
    }

    @Test
    void select_membersWithoutPreference_excluded() {
        givenPreferences("SEA", null, "");
        givenPool(attraction(1L, "SEA"), attraction(2L, "NATURE"), attraction(3L, "CAFE"),
                attraction(4L, "HISTORY"), attraction(5L, "SHOPPING"));

        CandidateSet result = selector(30).select(trip(), DAY_ID, null);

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

        CandidateSet result = selector(2).select(trip(), DAY_ID, null);

        assertThat(result.preferences()).containsExactly(CandidateSelector.DEFAULT_PREFERENCE);
        assertThat(result.candidates()).extracting(Candidate::attractionNo).containsExactlyInAnyOrder(2L, 4L);
    }

    @Test
    void select_poolBelowMinimum_throwsI006() {
        givenPreferences("SEA");
        givenPool(attraction(1L, "SEA"), attraction(2L, "SEA"), attraction(3L, "SEA"), attraction(4L, "SEA"));

        assertThatThrownBy(() -> selector(30).select(trip(), DAY_ID, null))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getResCode()).isEqualTo(ResCode.I006));
    }

    @Test
    void select_poolExactlyMinimum_ok() {
        givenPreferences("SEA");
        givenPool(attraction(1L, "SEA"), attraction(2L, "SEA"), attraction(3L, "SEA"), attraction(4L, "SEA"),
                attraction(5L, "SEA"));

        assertThat(selector(30).select(trip(), DAY_ID, null).candidates()).hasSize(5);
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

        Candidate first = selector(30).select(trip(), DAY_ID, null).candidates().getFirst();

        assertThat(first).isEqualTo(new Candidate(9L, "장소9", List.of(InterestTag.SEA, InterestTag.NIGHT_VIEW),
                90, 5000, new BigDecimal("33.4996"), new BigDecimal("126.5312")));
    }

    @Test
    void select_withStart_candidatesAroundStartOnly() {
        // 출발지가 동쪽 무리 옆이면 서쪽은 쓰지 않고, 지역 A·B 로 나누지 않는다
        givenPreferences("SEA");
        List<Attraction> pool = new ArrayList<>();
        pool.addAll(cluster(1, 20, "SEA", WEST));
        pool.addAll(cluster(101, 20, "SEA", EAST));
        given(attractionDao.findTagged(JEJU)).willReturn(pool);

        CandidateSet result = areaSelector().select(trip(), DAY_ID, start(EAST[0] + 0.02, EAST[1]));

        assertThat(result.startApplied()).isTrue();
        assertThat(result.regions()).isEmpty();
        assertThat(result.candidates()).hasSize(20)
                .allSatisfy(candidate -> assertThat(candidate.region()).isNull())
                .extracting(Candidate::attractionNo).allMatch(no -> no > 100);
    }

    @Test
    void select_startNearSparsePlaces_widensRadius() {
        // 출발지에서 8~9km 떨어진 곳에만 장소가 있으면 10km 로 넓혀 고른다
        givenPreferences("SEA");
        List<Attraction> pool = new ArrayList<>(cluster(1, 15, "SEA", EAST));
        given(attractionDao.findTagged(JEJU)).willReturn(pool);
        double eightKmWest = 8.5 / (111.32 * Math.cos(Math.toRadians(33.4)));

        CandidateSet result = areaSelector().select(trip(), DAY_ID, start(EAST[0], EAST[1] - eightKmWest));

        assertThat(result.startApplied()).isTrue();
        assertThat(result.candidates()).hasSize(15);
    }

    @Test
    void select_startOutsideJeju_fallsBackToRegions() {
        // 서울 출발지 근처에는 장소가 없다. 출발지 없이 지역 A·B 로 고른다
        givenPreferences("SEA");
        List<Attraction> pool = new ArrayList<>();
        pool.addAll(cluster(1, 20, "SEA", WEST));
        pool.addAll(cluster(101, 20, "SEA", EAST));
        given(attractionDao.findTagged(JEJU)).willReturn(pool);

        CandidateSet result = areaSelector().select(trip(), DAY_ID, start(37.5665, 126.9780));

        assertThat(result.startApplied()).isFalse();
        assertThat(result.regions()).hasSize(2);
    }

    @Test
    void select_noStart_startNotApplied() {
        givenPreferences("SEA");
        given(attractionDao.findTagged(JEJU)).willReturn(cluster(1, 20, "SEA", WEST));

        assertThat(areaSelector().select(trip(), DAY_ID, null).startApplied()).isFalse();
    }

    @Test
    void select_placesOnOtherDays_excluded() {
        // 1~5번은 다른 일차에, 6번은 대안을 받는 일차에 있다. 직접 추가한 항목은 관광지 번호가 없다
        givenPreferences("SEA");
        given(attractionDao.findTagged(JEJU)).willReturn(cluster(1, 20, "SEA", WEST));
        List<TripItem> items = new ArrayList<>();
        for (long no = 1; no <= 5; no++) {
            items.add(tripItem(DAY_ID + 1, no));
        }
        items.add(tripItem(DAY_ID, 6L));
        items.add(tripItem(DAY_ID + 1, null));
        given(tripItemDao.findByTripId(TRIP_ID)).willReturn(items);

        assertThat(selector(30).select(trip(), DAY_ID, null).candidates()).extracting(Candidate::attractionNo)
                .hasSize(15).contains(6L).doesNotContain(1L, 2L, 3L, 4L, 5L);
        assertThat(areaSelector().select(trip(), DAY_ID, start(WEST[0], WEST[1])).candidates())
                .extracting(Candidate::attractionNo).hasSize(15).doesNotContain(1L, 2L, 3L, 4L, 5L);
    }

    private static TripItem tripItem(Long dayId, Long attractionNo) {
        TripItem item = new TripItem();
        item.setDayId(dayId);
        item.setAttractionNo(attractionNo);
        return item;
    }

    private static StartPoint start(double latitude, double longitude) {
        return new StartPoint("출발지", BigDecimal.valueOf(latitude), BigDecimal.valueOf(longitude));
    }

    private static List<Candidate> inRegion(CandidateSet result, String region) {
        return result.candidates().stream().filter(candidate -> region.equals(candidate.region())).toList();
    }

    /** 후보 사이 가장 먼 직선거리(km). */
    private static double maxDistanceKm(List<Candidate> candidates) {
        double max = 0;
        for (Candidate a : candidates) {
            for (Candidate b : candidates) {
                double dy = (a.latitude().doubleValue() - b.latitude().doubleValue()) * 111.32;
                double dx = (a.longitude().doubleValue() - b.longitude().doubleValue()) * 111.32
                        * Math.cos(Math.toRadians(33.4));
                max = Math.max(max, Math.hypot(dx, dy));
            }
        }
        return max;
    }

    /** center 주변 2km 안에 count 곳 (위도 0.001도, 약 110m 간격). */
    private static List<Attraction> cluster(long from, int count, String tags, double[] center) {
        List<Attraction> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            list.add(attraction(from + i, tags, center[0] + i * 0.001, center[1]));
        }
        return list;
    }

    /** start 에서 동쪽으로 약 1.5km 간격으로 count 곳. */
    private static List<Attraction> line(long from, int count, String tags, double[] start) {
        double step = 1.5 / (111.32 * Math.cos(Math.toRadians(33.4)));
        List<Attraction> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            list.add(attraction(from + i, tags, start[0], start[1] + i * step));
        }
        return list;
    }

    private static Attraction attraction(long no, String tags, double latitude, double longitude) {
        Attraction attraction = attraction(no, tags);
        attraction.setLatitude(BigDecimal.valueOf(latitude));
        attraction.setLongitude(BigDecimal.valueOf(longitude));
        return attraction;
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

    /** 번호 from 부터 count 곳, 모두 같은 태그. */
    private static List<Attraction> attractions(long from, int count, String tags) {
        List<Attraction> list = new ArrayList<>();
        for (long no = from; no < from + count; no++) {
            list.add(attraction(no, tags));
        }
        return list;
    }

    /** 태그가 정확히 csv 와 같은 후보 수. */
    private static long countExactTags(List<Candidate> candidates, String csv) {
        List<InterestTag> tags = InterestTag.fromCsv(csv);
        return candidates.stream().filter(candidate -> candidate.interestTags().equals(tags)).count();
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
