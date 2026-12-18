package com.ssafy.tastesync.model.dto;

import java.time.LocalDateTime;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * trip_invites 테이블. 여행마다 가장 최근 코드 하나만 쓴다.
 * 새 코드를 발급하면 이전 코드는 expires_at 을 현재로 바꿔 즉시 만료한다. 지우지 않는다.
 */
@Getter
@Setter
@NoArgsConstructor
public class TripInvite {

    private Long inviteId;
    private Long tripId;
    private String code;
    private LocalDateTime expiresAt;
    private Long createdBy;
    private LocalDateTime createdAt;

    public static TripInvite of(Long tripId, String code, LocalDateTime expiresAt, Long createdBy) {
        TripInvite invite = new TripInvite();
        invite.setTripId(tripId);
        invite.setCode(code);
        invite.setExpiresAt(expiresAt);
        invite.setCreatedBy(createdBy);
        return invite;
    }

    /** now 가 만료 시각과 같거나 지났으면 만료다. */
    public boolean isExpiredAt(LocalDateTime now) {
        return !now.isBefore(expiresAt);
    }
}
