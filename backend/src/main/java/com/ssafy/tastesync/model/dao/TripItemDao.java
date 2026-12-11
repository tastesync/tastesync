package com.ssafy.tastesync.model.dao;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;

import com.ssafy.tastesync.model.dto.TripItem;

@Mapper
public interface TripItemDao {

    /** 여행의 모든 항목. 일차(day_no) 순, 일차 안에서는 sort_order 순. */
    List<TripItem> findByTripId(Long tripId);
}
