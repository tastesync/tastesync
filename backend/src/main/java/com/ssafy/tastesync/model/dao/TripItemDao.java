package com.ssafy.tastesync.model.dao;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.tastesync.model.dto.TripItem;

/**
 * trip_items. 한 일차의 sort_order 는 항상 1부터 빈틈없이 이어지게 서비스가 유지한다.
 * 일정을 바꾸는 메서드는 TripVersionService.advance 다음에만 부른다. (advance 가 여행 행을 잠가서 같은 여행의 편집이 한 줄로 처리된다)
 */
@Mapper
public interface TripItemDao {

    /** 여행의 모든 항목. 일차(day_no) 순, 일차 안에서는 sort_order 순. */
    List<TripItem> findByTripId(Long tripId);

    /** 항목이 이 여행에 속할 때만 돌려준다. 없거나 다른 여행의 항목이면 null. */
    TripItem findByIdAndTripId(@Param("itemId") Long itemId, @Param("tripId") Long tripId);

    /** 일차의 항목. sort_order 순. */
    List<TripItem> findByDayId(Long dayId);

    /** 일차의 가장 큰 sort_order. 항목이 없으면 0. */
    int findMaxSortOrder(Long dayId);

    /** itemId 를 채운다. */
    int insert(TripItem item);

    int insertAll(List<TripItem> items);

    /** 일차, 순서, 장소 정보, 시각, 체류 시간, 비용, 메모를 모두 바꾼다. */
    int update(TripItem item);

    int updateSortOrder(@Param("itemId") Long itemId, @Param("sortOrder") int sortOrder);

    int delete(Long itemId);

    int deleteByDayId(Long dayId);
}
