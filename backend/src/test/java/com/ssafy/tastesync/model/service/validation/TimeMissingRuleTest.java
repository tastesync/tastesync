package com.ssafy.tastesync.model.service.validation;

import static com.ssafy.tastesync.model.service.validation.ValidationFixtures.item;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.ssafy.tastesync.model.dto.enums.RuleCode;
import com.ssafy.tastesync.model.dto.enums.Severity;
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
    void check_allFilled_noIssue() {
        assertThat(rule.check(List.of(item(1, "10:00", 60), item(2, "11:00", 0)))).isEmpty();
    }

    @Test
    void check_empty_noIssue() {
        assertThat(rule.check(List.of())).isEmpty();
    }
}
