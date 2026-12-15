package com.ssafy.tastesync.model.service.validation;

import static com.ssafy.tastesync.model.service.validation.ValidationFixtures.PROPERTIES;
import static com.ssafy.tastesync.model.service.validation.ValidationFixtures.item;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.ssafy.tastesync.model.dto.enums.RuleCode;
import com.ssafy.tastesync.model.dto.enums.Severity;

class DayLengthRuleTest {

    private final DayLengthRule rule = new DayLengthRule(PROPERTIES);

    @Test
    void check_exactlyTwelveHours_noIssue() {
        assertThat(rule.check(List.of(item(1, "08:00", 360), item(2, "14:00", 360)))).isEmpty();
    }

    @Test
    void check_overTwelveHours_dayWarning() {
        assertThat(rule.check(List.of(item(1, "08:00", 360), item(2, "14:00", 361)))).singleElement()
                .satisfies(issue -> {
                    assertThat(issue.ruleCode()).isEqualTo(RuleCode.DAY_TOO_LONG);
                    assertThat(issue.severity()).isEqualTo(Severity.WARNING);
                    assertThat(issue.itemOrder()).isNull();
                    assertThat(issue.message()).isEqualTo("하루 체류 시간이 12시간을 넘어요");
                });
    }

    @Test
    void check_missingStay_excludedFromSum() {
        assertThat(rule.check(List.of(item(1, "08:00", 720), item(2, "20:00", null)))).isEmpty();
    }

    @Test
    void check_empty_noIssue() {
        assertThat(rule.check(List.of())).isEmpty();
    }
}
