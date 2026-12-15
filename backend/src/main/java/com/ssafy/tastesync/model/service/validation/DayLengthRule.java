package com.ssafy.tastesync.model.service.validation;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.ssafy.tastesync.config.ValidationProperties;
import com.ssafy.tastesync.model.dto.enums.RuleCode;
import com.ssafy.tastesync.model.dto.enums.Severity;
import com.ssafy.tastesync.model.dto.response.ScheduleItem;
import com.ssafy.tastesync.model.dto.response.ValidationIssue;

import lombok.RequiredArgsConstructor;

/**
 * DAY_TOO_LONG (WARNING): 하루 체류 시간 합이 상한(기본 12시간)을 넘는다. 상한과 같으면 통과다. (명세 검진 규칙 표, 설계 3.13)
 * 체류 시간이 빈 항목은 합에서 뺀다. 하루 전체의 문제라 itemOrder 는 null 이다.
 */
@Component
@RequiredArgsConstructor
public class DayLengthRule implements ValidationRule {

    static final String MESSAGE_FORMAT = "하루 체류 시간이 %d시간을 넘어요";

    private final ValidationProperties properties;

    @Override
    public List<ValidationIssue> check(List<ScheduleItem> items) {
        int totalStayMinutes = items.stream()
                .map(ScheduleItem::stayMinutes)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .sum();
        if (totalStayMinutes <= properties.maxDailyStayHours() * 60) {
            return List.of();
        }
        String message = MESSAGE_FORMAT.formatted(properties.maxDailyStayHours());
        return List.of(new ValidationIssue(RuleCode.DAY_TOO_LONG, Severity.WARNING, null, message));
    }
}
