package com.ssafy.tastesync.model.service.route;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import com.ssafy.tastesync.config.ValidationProperties;
import com.ssafy.tastesync.model.dto.response.ScheduleItem;
import com.ssafy.tastesync.model.service.route.TravelTimes.Leg;

class TravelTimesTest {

    private static final ValidationProperties VALIDATION = new ValidationProperties(30, 12);
    private static final ScheduleItem A = place(1L, "33.5000", "126.5000");
    // 경도 0.2158 ≈ 20km → 30km/h 로 약 40분
    private static final ScheduleItem B = place(2L, "33.5000", "126.7158");
    private static final ScheduleItem NO_COORDINATES = place(3L, null, null);

    @Test
    void minutes_kakaoRoute_usesDriveTime() {
        TravelTimes travelTimes = new TravelTimes((a, b, c, d) -> 1500, VALIDATION);

        assertThat(travelTimes.minutes(A, B)).isEqualTo(25.0);
    }

    @Test
    void minutes_noRoute_fallsBackToStraightLineEstimate() {
        TravelTimes travelTimes = new TravelTimes(new FakeRouteGateway(), VALIDATION);

        assertThat(travelTimes.minutes(A, B)).isCloseTo(40.0, within(0.5));
        assertThat(travelTimes.minutes(A, B)).isEqualTo(travelTimes.estimateMinutes(A, B));
    }

    @Test
    void minutes_sameItemOrNoCoordinates_zeroWithoutCall() {
        AtomicInteger calls = new AtomicInteger();
        TravelTimes travelTimes = new TravelTimes((a, b, c, d) -> {
            calls.incrementAndGet();
            return 600;
        }, VALIDATION);

        List<Double> minutes = travelTimes.minutes(List.of(new Leg(A, A), new Leg(A, NO_COORDINATES), new Leg(A, B)));

        assertThat(minutes).containsExactly(0.0, 0.0, 10.0);
        assertThat(calls).hasValue(1);
    }

    @Test
    void fromPrevious_firstNullThenRoundedUp() {
        TravelTimes travelTimes = new TravelTimes((a, b, c, d) -> 601, VALIDATION);

        assertThat(travelTimes.fromPrevious(List.of(A, B, NO_COORDINATES, A))).containsExactly(null, 11, null, null);
        assertThat(travelTimes.fromPrevious(List.of())).isEmpty();
    }

    private static ScheduleItem place(Long no, String latitude, String longitude) {
        return new ScheduleItem(null, no.intValue(), no, "장소" + no, null,
                latitude == null ? null : new BigDecimal(latitude), longitude == null ? null : new BigDecimal(longitude),
                LocalTime.of(9, 0), 60, 0);
    }
}
