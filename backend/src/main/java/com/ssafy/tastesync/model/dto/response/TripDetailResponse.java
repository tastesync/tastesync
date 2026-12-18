package com.ssafy.tastesync.model.dto.response;

import java.time.LocalDate;
import java.util.List;

import com.ssafy.tastesync.model.dto.TripDetailRow;
import com.ssafy.tastesync.model.dto.enums.TripRole;

/**
 * 여행 상세. 화면은 version 을 보관했다가 일정을 바꾸는 요청의 expectedVersion 으로 보낸다.
 * 참여자는 방장이 먼저, 그다음 참여 순서다. 일차는 day_no 순, 항목은 sort_order 순이다.
 * invite 는 가장 최근 초대 코드(만료됐어도 넣는다, F06). 발급한 적이 없으면 null. 참여자 모두 본다.
 */
public record TripDetailResponse(
        Long tripId,
        String title,
        LocalDate startDate,
        LocalDate endDate,
        Integer sidoCode,
        String sidoName,
        Integer budget,
        Long version,
        TripRole myRole,
        List<TripMemberResponse> members,
        InviteResponse invite,
        List<DayResponse> days) {

    public static TripDetailResponse of(TripDetailRow trip, TripRole myRole, List<TripMemberResponse> members,
                                        InviteResponse invite, List<DayResponse> days) {
        return new TripDetailResponse(trip.getTripId(), trip.getTitle(), trip.getStartDate(), trip.getEndDate(),
                trip.getSidoCode(), trip.getSidoName(), trip.getBudget(), trip.getVersion(), myRole, members,
                invite, days);
    }
}
