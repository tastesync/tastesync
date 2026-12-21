package com.ssafy.tastesync.model.service.validation;

import static com.ssafy.tastesync.model.service.validation.ValidationFixtures.BASE_LAT;
import static com.ssafy.tastesync.model.service.validation.ValidationFixtures.BASE_LNG;
import static com.ssafy.tastesync.model.service.validation.ValidationFixtures.PROPERTIES;
import static com.ssafy.tastesync.model.service.validation.ValidationFixtures.item;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.ssafy.tastesync.model.dto.enums.RuleCode;
import com.ssafy.tastesync.model.dto.enums.Severity;
import com.ssafy.tastesync.model.dto.response.ValidationIssue;
import com.ssafy.tastesync.model.service.route.FakeRouteGateway;
import com.ssafy.tastesync.model.service.route.TravelTimes;

class TravelTimeRuleTest {

    /** 위도 0.1079도 ≈ 11.998km → 30km/h 로 약 23.996분 → 화면에는 24분 */
    private static final double LAT_12KM = BASE_LAT + 0.1079;

    private final TravelTimeRule rule = new TravelTimeRule(new TravelTimes(new FakeRouteGateway(), PROPERTIES));

    @Test
    void check_uc18_twelveKmWithTenMinuteGap_error() {
        // 분석 UC-18: 10:00~11:30, 다음 일정 11:40, 12km → 약 24분 필요
        List<ValidationIssue> issues = rule.check(List.of(
                item(1, "10:00", 90), item(2, "11:40", 60, LAT_12KM, BASE_LNG)));

        assertThat(issues).singleElement().satisfies(issue -> {
            assertThat(issue.ruleCode()).isEqualTo(RuleCode.TRAVEL_TOO_SHORT);
            assertThat(issue.severity()).isEqualTo(Severity.ERROR);
            assertThat(issue.itemOrder()).isEqualTo(2);
            assertThat(issue.message()).isEqualTo("이전 장소에서 이동하려면 약 24분이 필요해요");
        });
    }

    @Test
    void check_gapCoversTravelTime_noIssue() {
        assertThat(rule.check(List.of(item(1, "10:00", 90), item(2, "11:54", 60, LAT_12KM, BASE_LNG)))).isEmpty();
    }

    @Test
    void check_gapOneMinuteShort_error() {
        assertThat(rule.check(List.of(item(1, "10:00", 90), item(2, "11:53", 60, LAT_12KM, BASE_LNG))))
                .extracting(ValidationIssue::itemOrder).containsExactly(2);
    }

    @Test
    void check_missingCoordinates_skipped() {
        assertThat(rule.check(List.of(item(1, "10:00", 90), item(2, "11:31", 60, null, null)))).isEmpty();
        assertThat(rule.check(List.of(item(1, "10:00", 90, null, BASE_LNG), item(2, "11:31", 60, LAT_12KM, BASE_LNG))))
                .isEmpty();
    }

    @Test
    void check_itemWithoutTime_skippedAndNeighborsCompared() {
        List<ValidationIssue> issues = rule.check(List.of(
                item(1, "10:00", 90), item(2, null, null, BASE_LAT, BASE_LNG), item(3, "11:40", 60, LAT_12KM, BASE_LNG)));

        assertThat(issues).extracting(ValidationIssue::itemOrder).containsExactly(3);
    }

    @Test
    void check_samePlace_noIssueEvenWithoutGap() {
        assertThat(rule.check(List.of(item(1, "10:00", 90), item(2, "11:30", 60)))).isEmpty();
    }

    @Test
    void check_overlappingDistantItems_alsoReported() {
        // 겹친 두 항목은 간격이 음수라 이동 시간 규칙에도 걸린다 (D9: 둘 다 기록)
        assertThat(rule.check(List.of(item(1, "10:00", 90), item(2, "11:00", 60, LAT_12KM, BASE_LNG))))
                .extracting(ValidationIssue::ruleCode).containsExactly(RuleCode.TRAVEL_TOO_SHORT);
    }
}
