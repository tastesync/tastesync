package com.ssafy.tastesync.model.service.validation;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import com.ssafy.tastesync.model.dto.enums.RuleCode;
import com.ssafy.tastesync.model.dto.enums.Severity;
import com.ssafy.tastesync.model.dto.response.ScheduleItem;
import com.ssafy.tastesync.model.dto.response.ValidationIssue;
import com.ssafy.tastesync.model.service.route.TravelTimes;
import com.ssafy.tastesync.model.service.route.TravelTimes.Leg;

import lombok.RequiredArgsConstructor;

/**
 * TRAVEL_TOO_SHORT (ERROR): 두 장소 사이 이동 시간보다 앞 일정 종료와 다음 일정 시작 사이 간격이 짧다.
 * (명세 검진 규칙 표, 설계 3.13, 분석 UC-18)
 * <ul>
 *   <li>이동 시간은 카카오 자동차 길찾기 시간이다. 경로가 없거나 호출이 실패한 구간은 직선거리를 평균 속도(기본 30km/h)로
 *       나눈 추정을 쓴다 ({@link TravelTimes}, 회의: 검진 이동 시간 기준을 카카오로 변경). AI 대안 배치와 같은 값이다.</li>
 *   <li>방문 시각이나 체류 시간이 비어 있는 항목은 건너뛰고, 그 앞뒤의 시각이 있는 항목끼리 비교한다.</li>
 *   <li>두 장소 중 하나라도 좌표가 없으면 그 두 항목은 검사하지 않는다 (필요한 값: 좌표).</li>
 *   <li>시간이 겹친 두 항목은 간격이 음수라 이 규칙에도 걸린다. TIME_OVERLAP 과 함께 기록한다 (회의 1절 D9).</li>
 *   <li>이동 시간이 0분인 구간(같은 장소, 5m 이내)은 검사하지 않는다.</li>
 *   <li>문제는 뒤 항목에 붙이고, 필요한 시간은 분 단위로 올려서 보여 준다.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class TravelTimeRule implements ValidationRule {

    static final String MESSAGE_FORMAT = "이전 장소에서 이동하려면 약 %d분이 필요해요";

    private final TravelTimes travelTimes;

    @Override
    public List<ValidationIssue> check(List<ScheduleItem> items) {
        List<Leg> legs = new ArrayList<>();
        ScheduleItem previous = null;
        for (ScheduleItem item : items) {
            if (item.visitTime() == null || item.stayMinutes() == null) {
                continue;
            }
            if (previous != null) {
                legs.add(new Leg(previous, item));
            }
            previous = item;
        }
        List<Double> required = travelTimes.minutes(legs);

        List<ValidationIssue> issues = new ArrayList<>();
        for (int i = 0; i < legs.size(); i++) {
            ScheduleItem from = legs.get(i).from();
            ScheduleItem to = legs.get(i).to();
            double requiredMinutes = required.get(i);
            int gapMinutes = startMinutes(to) - (startMinutes(from) + from.stayMinutes());
            if (requiredMinutes > 0 && gapMinutes < requiredMinutes) {
                String message = MESSAGE_FORMAT.formatted((int) Math.ceil(requiredMinutes));
                issues.add(new ValidationIssue(RuleCode.TRAVEL_TOO_SHORT, Severity.ERROR, to.sortOrder(), message));
            }
        }
        return issues;
    }

    private static int startMinutes(ScheduleItem item) {
        return item.visitTime().getHour() * 60 + item.visitTime().getMinute();
    }
}
