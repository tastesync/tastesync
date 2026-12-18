package com.ssafy.tastesync.model.dao;

import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.tastesync.model.dto.TripInvite;

@Mapper
public interface TripInviteDao {

    /** 성공하면 invite.inviteId 에 새 번호가 채워진다. 코드가 겹치면 DuplicateKeyException. */
    int insert(TripInvite invite);

    /** 이 여행에서 아직 만료되지 않은 코드의 만료 시각을 now 로 바꾼다. */
    int expireActive(@Param("tripId") Long tripId, @Param("now") LocalDateTime now);

    /** 만료 여부와 관계없이 코드로 찾는다. 없으면 null. */
    TripInvite findByCode(String code);

    /** 이 여행에서 가장 최근에 발급한 코드. 만료된 코드도 돌려준다. 발급한 적이 없으면 null. */
    TripInvite findLatestByTripId(Long tripId);
}
