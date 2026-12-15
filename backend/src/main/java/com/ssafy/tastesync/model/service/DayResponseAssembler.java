package com.ssafy.tastesync.model.service;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.ssafy.tastesync.model.dto.TripDay;
import com.ssafy.tastesync.model.dto.TripItem;
import com.ssafy.tastesync.model.dto.response.DayResponse;
import com.ssafy.tastesync.model.dto.response.ItemResponse;
import com.ssafy.tastesync.model.dto.response.ScheduleItem;
import com.ssafy.tastesync.model.service.validation.ValidationService;

import lombok.RequiredArgsConstructor;

/**
 * 일차 응답을 만든다. 여행 상세와 모든 일정 편집 응답이 함께 쓴다.
 * 비용이 없는 항목은 합계에서 빼고 hasUnknownCost 로 알린다. 비용은 1인 기준이다.
 * 검진 결과는 B 의 ValidationService 로 매번 계산한다(저장하지 않는다).
 */
@Component
@RequiredArgsConstructor
public class DayResponseAssembler {

    private final ValidationService validationService;

    /** items 는 이 일차의 항목을 sort_order 순으로 넘긴다. */
    public DayResponse assemble(TripDay day, List<TripItem> items) {
        int totalCost = items.stream()
                .map(TripItem::getCost)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .sum();
        boolean hasUnknownCost = items.stream().anyMatch(item -> item.getCost() == null);
        return new DayResponse(day.getDayId(), day.getDayNo(), day.getDate(),
                items.stream().map(ItemResponse::from).toList(), totalCost, hasUnknownCost,
                validationService.validateDay(items.stream().map(ScheduleItem::from).toList()));
    }
}
