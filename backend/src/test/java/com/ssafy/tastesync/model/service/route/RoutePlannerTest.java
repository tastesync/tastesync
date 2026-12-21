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
