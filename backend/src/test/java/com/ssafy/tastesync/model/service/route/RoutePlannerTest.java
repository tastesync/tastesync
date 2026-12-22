package com.ssafy.tastesync.model.service.route;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.ssafy.tastesync.config.ValidationProperties;
import com.ssafy.tastesync.model.dto.enums.InterestTag;
import com.ssafy.tastesync.model.dto.response.ScheduleItem;
import com.ssafy.tastesync.model.service.validation.TravelTimeRule;

/** 구간 이동 시간은 TravelTimes(카카오, 없으면 직선거리 추정). 검진과 같은 값이라 배치 결과는 검진을 통과한다. */
class RoutePlannerTest {

    private static final ValidationProperties VALIDATION = new ValidationProperties(30, 12);
    // 경도 0.0108 ≈ 1km (위도 33.5), 0.2158 ≈ 20km
    private static final String NEAR = "126.5108";
    private static final String FAR = "126.7158";

    @Test
    void plan_kakaoTime_usedAndPassesSameValidation() {
        // 직선 1km(추정 2분)인데 자동차로는 20분
        TravelTimes travelTimes = travelTimes((a, b, c, d) -> 20 * 60);

        List<ScheduleItem> items = new RoutePlanner(travelTimes).plan(twoPlaces(NEAR), tags());

        assertThat(items.get(1).visitTime()).isEqualTo(LocalTime.of(10, 20));
        assertThat(new TravelTimeRule(travelTimes).check(items)).isEmpty();
    }

    @Test
    void plan_kakaoShorterThanEstimate_usesKakao() {
        // 직선 20km(추정 약 44분)인데 자동차로 10분
        TravelTimes travelTimes = travelTimes((a, b, c, d) -> 10 * 60);

        List<ScheduleItem> items = new RoutePlanner(travelTimes).plan(twoPlaces(FAR), tags());

        assertThat(items.get(1).visitTime()).isEqualTo(LocalTime.of(10, 10));
        assertThat(new TravelTimeRule(travelTimes).check(items)).isEmpty();
    }

    @Test
    void plan_noRoute_fallsBackToEstimate() {
        TravelTimes travelTimes = travelTimes((a, b, c, d) -> null);

        List<ScheduleItem> items = new RoutePlanner(travelTimes).plan(twoPlaces(FAR), tags());

        assertThat(items.getFirst().visitTime()).isEqualTo(LocalTime.of(9, 0));
        assertThat(items.get(1).visitTime()).isAfterOrEqualTo(LocalTime.of(10, 40));
        assertThat(new TravelTimeRule(travelTimes).check(items)).isEmpty();
    }

    @Test
    void plan_singlePlace_unchanged() {
        RoutePlanner planner = new RoutePlanner(travelTimes((a, b, c, d) -> 60));
        List<ScheduleItem> one = List.of(place(1L, "126.5000", "09:30"));

        assertThat(planner.plan(one, List.of(List.of(InterestTag.SEA)))).isSameAs(one);
    }

    @Test
    void plan_withOrigin_firstVisitAfterTravelAndShownAsFirstTravel() {
        // 출발지는 1번 장소에서 서쪽 약 20km (30km/h 직선거리 추정 약 40분), 2번은 1번 동쪽 1km
        RoutePlanner planner = new RoutePlanner(travelTimes(new FakeRouteGateway()));
        ScheduleItem origin = place(0L, "126.2842", "09:00");

        List<ScheduleItem> items = planner.plan(twoPlaces(NEAR), tags(), origin);
        List<Integer> travel = planner.travelMinutesFromPrevious(items, origin);

        assertThat(items.getFirst().attractionNo()).isEqualTo(1L);
        assertThat(items.getFirst().visitTime()).isAfter(LocalTime.of(9, 30));
        assertThat(travel.getFirst()).isBetween(38, 42);
        assertThat(planner.travelMinutesFromPrevious(items).getFirst()).isNull();
    }

    @Test
    void plan_realJejuCityPlaces_noZigzag() {
        // 실제 사례: 저녁까지 기다리지 않으려고 이동 62분으로 돌던 6곳. 46분 이하로 돌 수 있다
        RoutePlanner planner = new RoutePlanner(travelTimes(new FakeRouteGateway()));
        List<ScheduleItem> places = List.of(
                jeju(69430L, "33.520914", "126.545662", 90), jeju(69600L, "33.515870", "126.512082", 90),
                jeju(69659L, "33.509390", "126.472475", 90), jeju(72446L, "33.481385", "126.517857", 90),
                jeju(106719L, "33.475972", "126.548169", 60), jeju(106735L, "33.472958", "126.484813", 60));
        List<List<InterestTag>> tags = List.of(List.of(InterestTag.SEA), List.of(InterestTag.SEA),
                List.of(InterestTag.SEA), List.of(InterestTag.CULTURE_ART), List.of(InterestTag.RESTAURANT),
                List.of(InterestTag.RESTAURANT));

        List<ScheduleItem> items = planner.plan(places, tags);

        int drive = planner.travelMinutesFromPrevious(items).stream().skip(1).mapToInt(Integer::intValue).sum();
        assertThat(drive).isLessThanOrEqualTo(46);
        List<LocalTime> meals = items.stream().filter(item -> item.attractionNo() > 106000L)
                .map(ScheduleItem::visitTime).toList();
        assertThat(meals.getFirst()).isBetween(LocalTime.of(11, 30), LocalTime.of(13, 30));
        assertThat(meals.getLast()).isBetween(LocalTime.of(17, 30), LocalTime.of(19, 30));
    }

    private static ScheduleItem jeju(long no, String latitude, String longitude, int stayMinutes) {
        return new ScheduleItem(null, 1, no, "장소" + no, null, new BigDecimal(latitude), new BigDecimal(longitude),
                LocalTime.of(9, 0), stayMinutes, 0);
    }

    private static TravelTimes travelTimes(RouteGateway gateway) {
        return new TravelTimes(gateway, VALIDATION);
    }

    private static List<ScheduleItem> twoPlaces(String secondLongitude) {
        return List.of(place(1L, "126.5000", "09:00"), place(2L, secondLongitude, "09:00"));
    }

    private static List<List<InterestTag>> tags() {
        return List.of(List.of(InterestTag.SEA), List.of(InterestTag.SEA));
    }

    private static ScheduleItem place(Long no, String longitude, String visitTime) {
        return new ScheduleItem(null, no.intValue(), no, "장소" + no, null, new BigDecimal("33.5000"),
                new BigDecimal(longitude), LocalTime.parse(visitTime), 60, 0);
    }
}
