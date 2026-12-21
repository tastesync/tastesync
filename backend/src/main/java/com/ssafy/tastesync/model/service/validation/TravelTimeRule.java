package com.ssafy.tastesync.model.service.validation;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import com.ssafy.tastesync.config.ValidationProperties;
import com.ssafy.tastesync.model.dto.enums.RuleCode;
import com.ssafy.tastesync.model.dto.enums.Severity;
import com.ssafy.tastesync.model.dto.response.ScheduleItem;
import com.ssafy.tastesync.model.dto.response.ValidationIssue;

import lombok.RequiredArgsConstructor;

/**
 * TRAVEL_TOO_SHORT (ERROR): 두 장소의 하버사인 직선거리를 평균 속도(기본 30km/h)로 나눈 이동 시간보다
 * 앞 일정 종료와 다음 일정 시작 사이 간격이 짧다. (명세 검진 규칙 표, 설계 3.13, 분석 UC-18)
 * <ul>
 *   <li>방문 시각이나 체류 시간이 비어 있는 항목은 건너뛰고, 그 앞뒤의 시각이 있는 항목끼리 비교한다.</li>
 *   <li>두 장소 중 하나라도 좌표가 없으면 그 두 항목은 검사하지 않는다 (필요한 값: 좌표).</li>
 *   <li>시간이 겹친 두 항목은 간격이 음수라 이 규칙에도 걸린다. TIME_OVERLAP 과 함께 기록한다 (회의 1절 D9).</li>
 *   <li>같은 장소(거리 0)는 이동 시간이 0분이라 검사하지 않는다.</li>
 *   <li>문제는 뒤 항목에 붙이고, 필요한 시간은 분 단위로 올려서 보여 준다 (12km → 24분).</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class TravelTimeRule implements ValidationRule {

    static final String MESSAGE_FORMAT = "이전 장소에서 이동하려면 약 %d분이 필요해요";
    private static final double EARTH_RADIUS_KM = 6371.0;

    private final ValidationProperties properties;

    @Override
    public List<ValidationIssue> check(List<ScheduleItem> items) {
        List<ValidationIssue> issues = new ArrayList<>();
        ScheduleItem previous = null;
        for (ScheduleItem item : items) {
            if (item.visitTime() == null || item.stayMinutes() == null) {
                continue;
            }
            if (previous != null) {
                double requiredMinutes = travelMinutes(previous, item, properties.averageSpeedKmh());
                int gapMinutes = startMinutes(item) - (startMinutes(previous) + previous.stayMinutes());
                if (requiredMinutes > 0 && gapMinutes < requiredMinutes) {
                    String message = MESSAGE_FORMAT.formatted((int) Math.ceil(requiredMinutes));
                    issues.add(new ValidationIssue(RuleCode.TRAVEL_TOO_SHORT, Severity.ERROR, item.sortOrder(), message));
                }
            }
            previous = item;
        }
        return issues;
    }

    /**
     * 두 장소 사이 이동에 필요한 시간(분, 소수). 이 규칙과 같은 계산이 필요한 곳(AI 대안 시각 조정)도 쓴다.
     * 둘 중 하나라도 좌표가 없으면 0 이다.
     */
    public static double travelMinutes(ScheduleItem from, ScheduleItem to, int averageSpeedKmh) {
        if (!hasCoordinates(from) || !hasCoordinates(to)) {
            return 0;
        }
        return haversineKm(from, to) / averageSpeedKmh * 60;
    }

    /** 두 장소 사이의 직선거리(km). 하버사인 공식. */
    private static double haversineKm(ScheduleItem from, ScheduleItem to) {
        double lat1 = Math.toRadians(from.latitude().doubleValue());
        double lat2 = Math.toRadians(to.latitude().doubleValue());
        double dLat = lat2 - lat1;
        double dLng = Math.toRadians(to.longitude().doubleValue() - from.longitude().doubleValue());
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(lat1) * Math.cos(lat2) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(a));
    }

    private static boolean hasCoordinates(ScheduleItem item) {
        return item.latitude() != null && item.longitude() != null;
    }

    private static int startMinutes(ScheduleItem item) {
        return item.visitTime().getHour() * 60 + item.visitTime().getMinute();
    }
}
