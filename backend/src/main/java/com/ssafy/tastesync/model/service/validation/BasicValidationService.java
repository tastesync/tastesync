package com.ssafy.tastesync.model.service.validation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;

import com.ssafy.tastesync.model.dto.enums.Severity;
import com.ssafy.tastesync.model.dto.enums.ValidationStatus;
import com.ssafy.tastesync.model.dto.response.ScheduleItem;
import com.ssafy.tastesync.model.dto.response.ValidationIssue;
import com.ssafy.tastesync.model.dto.response.ValidationResult;

import lombok.RequiredArgsConstructor;

/**
 * 등록된 검진 규칙(TimeMissing, TimeOverlap, TravelTime, DayLength)을 모두 실행하고 결과를 요약한다. (설계 3.13·4.19)
 * DB 에 접근하지 않으므로 트랜잭션을 쓰지 않는다.
 */
@Service
@RequiredArgsConstructor
public class BasicValidationService implements ValidationService {

    /** 항목 순서대로, 같은 항목 안에서는 규칙 코드 순서대로 보여 준다. 하루 전체 문제(itemOrder null)는 맨 뒤다. */
    private static final Comparator<ValidationIssue> DISPLAY_ORDER =
            Comparator.comparing(ValidationIssue::itemOrder, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(ValidationIssue::ruleCode);

    private final List<ValidationRule> rules;

    @Override
    public ValidationResult validateDay(List<ScheduleItem> items) {
        List<ScheduleItem> target = items == null ? List.of() : items;
        List<ValidationIssue> issues = new ArrayList<>();
        for (ValidationRule rule : rules) {
            issues.addAll(rule.check(target));
        }
        issues.sort(DISPLAY_ORDER);
        return new ValidationResult(summarize(issues), List.copyOf(issues));
    }

    /** ERROR 가 있으면 HAS_ERRORS, WARNING 만 있으면 HAS_WARNINGS, 없으면 PASS. */
    private ValidationStatus summarize(List<ValidationIssue> issues) {
        if (issues.stream().anyMatch(issue -> issue.severity() == Severity.ERROR)) {
            return ValidationStatus.HAS_ERRORS;
        }
        return issues.isEmpty() ? ValidationStatus.PASS : ValidationStatus.HAS_WARNINGS;
    }
}
