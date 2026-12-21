package com.ssafy.tastesync.model.dao;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.tastesync.model.dto.Trip;
import com.ssafy.tastesync.model.dto.TripDetailRow;
import com.ssafy.tastesync.model.dto.TripSummaryRow;

@Mapper
public interface TripDao {

    /** B 의 AI 대안도 시도 코드와 version 을 읽으려고 쓴다. (읽기 전용) */
    Trip findById(Long tripId);

    /** 시도 이름을 붙인 여행 정보. */
    TripDetailRow findDetailById(Long tripId);

    boolean existsById(Long tripId);

    /** 이 회원이 만든(방장인) 여행이 있는지. 있으면 탈퇴할 수 없다. */
    boolean existsByOwner(Long mno);

    /** 내가 만든 여행과 참여한 여행. 최신순. */
    List<TripSummaryRow> findByMno(Long mno);

    /** 성공하면 trip.tripId 에 새 번호가 채워진다. */
    int insert(Trip trip);

    /** 제목과 예산만 바꾼다. version 은 바꾸지 않는다. (TripVersionService 가 바꾼다) */
    int update(@Param("tripId") Long tripId, @Param("title") String title, @Param("budget") Integer budget);

    /**
     * version 이 expectedVersion 과 같을 때만 1 올린다. 0 이면 다른 요청이 먼저 바꾼 것이다.
     * TripVersionService 만 호출한다.
     */
    int updateVersion(@Param("tripId") Long tripId, @Param("expectedVersion") Long expectedVersion);

    /**
     * 여행 행을 SELECT ... FOR UPDATE 로 잠근다. 트랜잭션이 끝날 때까지 같은 여행의 참여가 줄을 선다.
     * 없으면 null. (F06 참여에서 인원을 세기 전에 부른다)
     */
    Long lockById(Long tripId);

    /** 일차, 항목, 참여자, 초대, 선호는 ON DELETE CASCADE 로 함께 지워진다. */
    int delete(Long tripId);
}
