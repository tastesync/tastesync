package com.ssafy.tastesync.model.service;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.model.dto.enums.ValidationStatus;
import com.ssafy.tastesync.model.dto.request.AiPlanStart;
import com.ssafy.tastesync.model.dto.request.PlanApplyItem;
import com.ssafy.tastesync.model.dto.request.PlanApplyRequest;
import com.ssafy.tastesync.model.dto.response.AttractionReference;
import com.ssafy.tastesync.model.dto.response.DayResponse;
import com.ssafy.tastesync.model.dto.response.ScheduleChangeResponse;
import com.ssafy.tastesync.model.dto.response.ScheduleItem;
import com.ssafy.tastesync.model.dto.response.ValidationResult;
import com.ssafy.tastesync.model.service.route.TravelTimes;
import com.ssafy.tastesync.model.service.validation.ValidationService;

import lombok.RequiredArgsConstructor;

/**
 * 방장 확정 (설계 그림 3-21, 교류도 4-20, 명세 F11).
 * <p>
 * 장소 정보 채우기, 재검진, version 증가, 일차 교체를 한 트랜잭션으로 처리한다 (설계 3.12).
 * A 의 advance 와 replaceDay 는 부르는 쪽 트랜잭션 안에서만 동작한다(MANDATORY).
 * 검진 ERROR 는 advance 전에 거절한다 (교류도 4-20 순서, 6일차 안건 P2). 이때 일정과 version 은 그대로다.
 * 출발지를 보내면 검진 뒤에 그날 첫 항목으로 붙인다. 검진 결과의 itemOrder 가 화면의 대안 순서와 같게 하기 위해서다.
 * B 서비스 중 ScheduleService.replaceDay 를 부르는 것은 이 클래스뿐이다 (명세 A·B 연동 지점).
 */
@Service
@RequiredArgsConstructor
public class BasicPlanApplyService implements PlanApplyService {

    private static final int TIME_STEP_MINUTES = 5;

    private final TripAccessService tripAccessService;
    private final AttractionService attractionService;
    private final ValidationService validationService;
    private final TripVersionService tripVersionService;
    private final ScheduleService scheduleService;
    private final TravelTimes travelTimes;

    @Override
    @Transactional
    public ScheduleChangeResponse apply(Long mno, Long tripId, Long dayId, PlanApplyRequest request) {
        tripAccessService.requireOwner(tripId, mno);
        tripAccessService.requireDay(tripId, dayId);

        List<ScheduleItem> items = fillItems(request);
        rejectErrors(validationService.validateDay(items));
        if (request.start() != null) {
            items.addFirst(departure(request.start(), items.getFirst()));
        }

        long version = tripVersionService.advance(tripId, request.expectedVersion());
        DayResponse day = scheduleService.replaceDay(tripId, dayId, items);
        return new ScheduleChangeResponse(version, List.of(day));
    }

    /**
     * 요청 순서대로 ScheduleItem 을 만든다. itemId 는 null, sortOrder 는 1부터.
     * 장소명·주소·좌표·비용은 AttractionService.getReference 의 DB 값이고 (없는 관광지면 G001),
     * 방문 시각과 체류 시간만 요청 값을 쓴다 (명세 F11 3번, UC-17 제약).
     */
    private List<ScheduleItem> fillItems(PlanApplyRequest request) {
        List<ScheduleItem> items = new ArrayList<>(request.items().size());
        int sortOrder = 1;
        for (PlanApplyItem item : request.items()) {
            AttractionReference reference = attractionService.getReference(item.attractionNo());
            items.add(new ScheduleItem(null, sortOrder++, reference.attractionNo(), reference.placeName(),
                    reference.address(), reference.latitude(), reference.longitude(),
                    item.visitTime(), item.stayMinutes(), reference.estimatedCost()));
        }
        return items;
    }

    /**
     * 출발지 항목. 시각은 첫 장소 방문 시각에서 이동 시간을 뺀 출발 시각(5분 단위로 내림)이고, 체류 시간은 없으며 비용은 0 이다.
     */
    private ScheduleItem departure(AiPlanStart start, ScheduleItem firstPlace) {
        ScheduleItem origin = new ScheduleItem(null, 0, null, start.name(), null, start.latitude(), start.longitude(),
                null, null, 0);
        int arrival = firstPlace.visitTime().toSecondOfDay() / 60;
        int leave = Math.max(0, arrival - (int) Math.ceil(travelTimes.minutes(origin, firstPlace)));
        leave -= leave % TIME_STEP_MINUTES;
        return new ScheduleItem(null, 0, null, start.name(), null, start.latitude(), start.longitude(),
                LocalTime.of(leave / 60, leave % 60), null, 0);
    }

    /** ERROR 가 하나라도 있으면 I004(422)와 함께 검진 결과를 body 로 돌려준다. WARNING 만 있으면 적용한다 (UC-17 A1). */
    private void rejectErrors(ValidationResult result) {
        if (result.status() == ValidationStatus.HAS_ERRORS) {
            throw new BusinessException(ResCode.I004, result);
        }
    }
}
