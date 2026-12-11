package com.ssafy.tastesync.model.service;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.ssafy.tastesync.model.dto.TripDay;
import com.ssafy.tastesync.model.dto.TripItem;
import com.ssafy.tastesync.model.dto.response.DayResponse;
import com.ssafy.tastesync.model.dto.response.ItemResponse;

/**
 * 일차 응답을 만든다. 여행 상세와 모든 일정 편집 응답이 함께 쓴다.
 * 비용이 없는 항목은 합계에서 빼고 hasUnknownCost 로 알린다. 비용은 1인 기준이다.
 */
// TODO(4일차 연동): B 의 ValidationService.validateDay(items) 결과를 붙인다.
@Component
public class DayResponseAssembler {

    /** items 는 이 일차의 항목을 sort_order 순으로 넘긴다. */
    public DayResponse assemble(TripDay day, List<TripItem> items) {
        int totalCost = items.stream()
                .map(TripItem::getCost)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .sum();
        boolean hasUnknownCost = items.stream().anyMatch(item -> item.getCost() == null);
        return new DayResponse(day.getDayId(), day.getDayNo(), day.getDate(),
                items.stream().map(ItemResponse::from).toList(), totalCost, hasUnknownCost);
    }
}
