package com.ssafy.tastesync.model.service.validation;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import com.ssafy.tastesync.model.dto.enums.RuleCode;
import com.ssafy.tastesync.model.dto.enums.Severity;
import com.ssafy.tastesync.model.dto.response.ScheduleItem;
import com.ssafy.tastesync.model.dto.response.ValidationIssue;

/**
 * TIME_OVERLAP (ERROR): 앞 일정이 끝나기 전에 다음 일정이 시작된다. (명세 검진 규칙 표, 설계 3.13)
 * <ul>
 *   <li>[시작, 종료) 구간으로 비교하므로 끝과 시작이 맞닿으면 겹치지 않는다.</li>
 *   <li>방문 시각이나 체류 시간이 비어 있는 항목은 건너뛰고, 그 앞뒤의 시각이 있는 항목끼리 비교한다.</li>
 *   <li>시각은 00:00 부터 센 분으로 비교하고 자정을 넘어도 되돌리지 않는다 (23:00 + 120분 = 25:00).</li>
 *   <li>문제는 뒤 항목에 붙인다.</li>
 * </ul>
 */
@Component
public class TimeOverlapRule implements ValidationRule {

    static final String MESSAGE = "앞 일정과 시간이 겹쳐요";

    @Override
    public List<ValidationIssue> check(List<ScheduleItem> items) {
        List<ValidationIssue> issues = new ArrayList<>();
        ScheduleItem previous = null;
        for (ScheduleItem item : items) {
            if (item.visitTime() == null || item.stayMinutes() == null) {
                continue;
            }
            if (previous != null && startMinutes(item) < endMinutes(previous)) {
                issues.add(new ValidationIssue(RuleCode.TIME_OVERLAP, Severity.ERROR, item.sortOrder(), MESSAGE));
            }
            previous = item;
        }
        return issues;
    }

    private static int startMinutes(ScheduleItem item) {
        return item.visitTime().getHour() * 60 + item.visitTime().getMinute();
    }

    private static int endMinutes(ScheduleItem item) {
        return startMinutes(item) + item.stayMinutes();
    }
}
