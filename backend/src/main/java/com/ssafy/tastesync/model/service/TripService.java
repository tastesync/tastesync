package com.ssafy.tastesync.model.service;

import java.util.List;

import com.ssafy.tastesync.model.dto.request.TripCreateRequest;
import com.ssafy.tastesync.model.dto.request.TripUpdateRequest;
import com.ssafy.tastesync.model.dto.response.TripCreateResponse;
import com.ssafy.tastesync.model.dto.response.TripDetailResponse;
import com.ssafy.tastesync.model.dto.response.TripSummaryResponse;
import com.ssafy.tastesync.model.dto.response.TripUpdateResponse;

/**
 * F03 여행 관리.
 */
public interface TripService {

    /**
     * 여행(version 0), 기간만큼의 일차, 만든 회원의 OWNER 참여 정보를 한 트랜잭션으로 만든다.
     * @throws com.ssafy.tastesync.common.BusinessException 시작일이 종료일보다 늦으면 T004,
     *         기간이 최대 일수를 넘으면 C001, 없는 시도 코드면 G002
     */
    TripCreateResponse create(Long mno, TripCreateRequest request);

    /** 내가 만든 여행과 참여한 여행. 최신순. */
    List<TripSummaryResponse> getMyTrips(Long mno);

    /** @throws com.ssafy.tastesync.common.BusinessException 여행이 없으면 T001, 참여자가 아니면 A004 */
    TripDetailResponse getDetail(Long mno, Long tripId);

    /**
     * 제목과 예산만 바꾸고 version 을 올린다.
     * @throws com.ssafy.tastesync.common.BusinessException T001, 방장이 아니면 A004, version 이 다르면 T007
     */
    TripUpdateResponse update(Long mno, Long tripId, TripUpdateRequest request);

    /**
     * 여행을 지운다. 일차, 항목, 참여자, 초대, 선호가 함께 지워지고, 게시글의 스냅샷은 남는다.
     * @throws com.ssafy.tastesync.common.BusinessException T001, 방장이 아니면 A004, version 이 다르면 T007
     */
    void delete(Long mno, Long tripId, Long expectedVersion);
}
