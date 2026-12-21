package com.ssafy.tastesync.model.dao;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.tastesync.model.dto.TripMember;
import com.ssafy.tastesync.model.dto.TripMemberRow;

@Mapper
public interface TripMemberDao {

    /** 참여하지 않았으면 null. */
    TripMember findByTripIdAndMno(@Param("tripId") Long tripId, @Param("mno") Long mno);

    /** 방장이 먼저, 그다음 참여 시각 순. 회원 이름을 붙인다. */
    List<TripMemberRow> findByTripId(Long tripId);

    int insert(TripMember member);

    /** 방장을 포함한 참여 인원. */
    int countByTripId(Long tripId);

    /** 이 회원의 참여 정보를 모두 지운다. 관심 분야는 ON DELETE CASCADE 로 함께 지워진다. (탈퇴) */
    int deleteByMno(Long mno);
}
