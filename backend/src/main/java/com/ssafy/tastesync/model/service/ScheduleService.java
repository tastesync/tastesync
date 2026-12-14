package com.ssafy.tastesync.model.service;

import java.util.List;

import com.ssafy.tastesync.model.dto.request.ItemCreateRequest;
import com.ssafy.tastesync.model.dto.request.ItemOrderRequest;
import com.ssafy.tastesync.model.dto.request.ItemUpdateRequest;
import com.ssafy.tastesync.model.dto.response.DayResponse;
import com.ssafy.tastesync.model.dto.response.ScheduleChangeResponse;
import com.ssafy.tastesync.model.dto.response.ScheduleItem;

/**
 * F04 일정 편집. 참여자라면 누구나 편집할 수 있고, 모든 편집은 version 을 먼저 올린다(F12).
 * replaceDay 는 B 의 방장 확정(F11)이 부른다. 시그니처를 바꾸기 전에 B 에게 먼저 알린다.
 */
public interface ScheduleService {

    ScheduleChangeResponse create(Long mno, Long tripId, Long dayId, ItemCreateRequest request);

    ScheduleChangeResponse update(Long mno, Long tripId, Long itemId, ItemUpdateRequest request);

    ScheduleChangeResponse deleteItem(Long mno, Long tripId, Long itemId, Long expectedVersion);

    ScheduleChangeResponse changeOrder(Long mno, Long tripId, Long dayId, ItemOrderRequest request);

    /**
     * 일차의 항목을 모두 지우고 items 를 그 순서대로(1..n) 넣는다.
     * 권한 검사(requireOwner, requireDay)와 version 갱신(advance)은 부르는 쪽이 먼저 한다.
     * 부르는 쪽의 트랜잭션 안에서만 부를 수 있다.
     */
    DayResponse replaceDay(Long tripId, Long dayId, List<ScheduleItem> items);
}
