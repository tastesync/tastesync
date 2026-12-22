package com.ssafy.tastesync.model.service.validation;

import java.util.List;

import org.springframework.stereotype.Component;

import com.ssafy.tastesync.model.dto.enums.RuleCode;
import com.ssafy.tastesync.model.dto.enums.Severity;
import com.ssafy.tastesync.model.dto.response.ScheduleItem;
import com.ssafy.tastesync.model.dto.response.ValidationIssue;

/**
 * TIME_MISSING (WARNING): 방문 시각이나 체류 시간이 비어 있다. 항목마다 1건이다. (명세 검진 규칙 표, 설계 3.13)
 */
@Component
public class TimeMissingRule implements ValidationRule {

    static final String MESSAGE = "방문 시각이나 체류 시간이 비어 있어요";

    @Override
    public List<ValidationIssue> check(List<ScheduleItem> items) {
        return items.stream()
                .skip(startsWithDeparture(items) ? 1 : 0)
                .filter(item -> item.visitTime() == null || item.stayMinutes() == null)
                .map(item -> new ValidationIssue(RuleCode.TIME_MISSING, Severity.WARNING, item.sortOrder(), MESSAGE))
                .toList();
    }

    /** 첫 항목이 관광지가 아니고 시각만 있으면 출발지(숙소 등)로 본다. 머무는 곳이 아니라 체류 시간이 없어도 된다. */
    private static boolean startsWithDeparture(List<ScheduleItem> items) {
        if (items.isEmpty()) {
            return false;
        }
        ScheduleItem first = items.getFirst();
        return first.attractionNo() == null && first.visitTime() != null && first.stayMinutes() == null;
    }
}
