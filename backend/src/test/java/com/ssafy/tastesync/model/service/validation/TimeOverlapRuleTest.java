package com.ssafy.tastesync.model.service.validation;

import static com.ssafy.tastesync.model.service.validation.ValidationFixtures.item;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.ssafy.tastesync.model.dto.enums.RuleCode;
import com.ssafy.tastesync.model.dto.enums.Severity;
import com.ssafy.tastesync.model.dto.response.ValidationIssue;

class TimeOverlapRuleTest {

    private final TimeOverlapRule rule = new TimeOverlapRule();

    @Test
    void check_touchingBoundary_noIssue() {
        // 10:00 + 90분 = 11:30 종료, 다음이 11:30 시작 → [시작, 종료) 라 겹치지 않는다
        assertThat(rule.check(List.of(item(1, "10:00", 90), item(2, "11:30", 60)))).isEmpty();
    }

    @Test
    void check_oneMinuteBeforeEnd_errorOnLaterItem() {
        List<ValidationIssue> issues = rule.check(List.of(item(1, "10:00", 90), item(2, "11:29", 60)));

        assertThat(issues).singleElement().satisfies(issue -> {
            assertThat(issue.ruleCode()).isEqualTo(RuleCode.TIME_OVERLAP);
            assertThat(issue.severity()).isEqualTo(Severity.ERROR);
            assertThat(issue.itemOrder()).isEqualTo(2);
            assertThat(issue.message()).isEqualTo("앞 일정과 시간이 겹쳐요");
        });
    }

    @Test
    void check_itemWithoutTime_skippedAndNeighborsCompared() {
        List<ValidationIssue> issues = rule.check(List.of(
                item(1, "10:00", 120), item(2, null, 30), item(3, "11:00", 30)));

        assertThat(issues).extracting(ValidationIssue::itemOrder).containsExactly(3);
    }

    @Test
    void check_pastMidnight_noWrap() {
        // 23:00 + 120분 = 25:00 으로 보고 되돌리지 않는다 (M8)
        assertThat(rule.check(List.of(item(1, "23:00", 120), item(2, "23:30", 10))))
                .extracting(ValidationIssue::itemOrder).containsExactly(2);
    }

    @Test
    void check_singleOrEmpty_noIssue() {
        assertThat(rule.check(List.of())).isEmpty();
        assertThat(rule.check(List.of(item(1, "10:00", 60)))).isEmpty();
    }
}
