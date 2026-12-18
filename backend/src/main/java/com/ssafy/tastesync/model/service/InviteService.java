package com.ssafy.tastesync.model.service;

import com.ssafy.tastesync.model.dto.response.InviteResponse;
import com.ssafy.tastesync.model.dto.response.TripJoinResponse;

/**
 * F06 초대·참여. 초대와 참여는 일정이 아니라서 version 을 올리지 않는다.
 */
public interface InviteService {

    /**
     * 새 초대 코드를 발급한다. 같은 여행의 이전 코드는 즉시 만료한다.
     *
     * @throws com.ssafy.tastesync.common.BusinessException 여행이 없으면 T001, 방장이 아니면 A004
     */
    InviteResponse issue(Long mno, Long tripId);

    /**
     * 초대 코드로 참여한다. 이미 참여한 회원이면 기존 참여 정보를 돌려준다.
     *
     * @throws com.ssafy.tastesync.common.BusinessException 코드가 없거나 만료됐으면 T006, 인원이 다 찼으면 T008
     */
    TripJoinResponse join(Long mno, String code);
}
