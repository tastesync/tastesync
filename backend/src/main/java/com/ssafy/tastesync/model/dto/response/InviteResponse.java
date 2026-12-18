package com.ssafy.tastesync.model.dto.response;

import java.time.LocalDateTime;

import com.ssafy.tastesync.model.dto.TripInvite;

/**
 * 초대 코드. 여행 상세에는 가장 최근 코드를 만료됐어도 그대로 넣는다(화면이 "만료됨"을 보여 준다).
 *
 * @param expired 응답을 만든 시각 기준으로 만료됐으면 true
 */
public record InviteResponse(String code, LocalDateTime expiresAt, boolean expired) {

    public static InviteResponse of(TripInvite invite, LocalDateTime now) {
        return new InviteResponse(invite.getCode(), invite.getExpiresAt(), invite.isExpiredAt(now));
    }
}
