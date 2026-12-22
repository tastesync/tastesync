package com.ssafy.tastesync.model.service.validation;

import static com.ssafy.tastesync.model.service.validation.ValidationFixtures.item;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.ssafy.tastesync.model.dto.enums.RuleCode;
import com.ssafy.tastesync.model.dto.enums.Severity;
import com.ssafy.tastesync.model.dto.response.ScheduleItem;
import com.ssafy.tastesync.model.dto.response.ValidationIssue;

class TimeMissingRuleTest {

    private final TimeMissingRule rule = new TimeMissingRule();

    @Test
    void check_visitTimeOrStayMissing_warnsEachItem() {
        List<ValidationIssue> issues = rule.check(List.of(
                item(1, "10:00", 60), item(2, null, 60), item(3, "13:00", null), item(4, null, null)));

        assertThat(issues).extracting(ValidationIssue::itemOrder).containsExactly(2, 3, 4);
        assertThat(issues).allSatisfy(issue -> {
            assertThat(issue.ruleCode()).isEqualTo(RuleCode.TIME_MISSING);
            assertThat(issue.severity()).isEqualTo(Severity.WARNING);
            assertThat(issue.message()).isEqualTo("방문 시각이나 체류 시간이 비어 있어요");
        });
    }

    @Test
    void check_firstItemIsDeparture_noIssueOnlyAtFirst() {
        // 관광지가 아니고 시각만 있는 첫 항목은 출발지다. 첫 항목이 아니면 그대로 경고한다
        assertThat(rule.check(List.of(departure(1), item(2, "11:00", 60)))).isEmpty();
        assertThat(rule.check(List.of(item(1, "10:00", 60), departure(2))))
                .extracting(ValidationIssue::itemOrder).containsExactly(2);
    }

    private static ScheduleItem departure(int sortOrder) {
        return new ScheduleItem(null, sortOrder, null, "애월 숙소", null, null, null, LocalTime.of(10, 30), null, 0);
    }

    @Test
    void check_allFilled_noIssue() {
        assertThat(rule.check(List.of(item(1, "10:00", 60), item(2, "11:00", 0)))).isEmpty();
    }

    @Test
    void check_empty_noIssue() {
        assertThat(rule.check(List.of())).isEmpty();
    }
}
