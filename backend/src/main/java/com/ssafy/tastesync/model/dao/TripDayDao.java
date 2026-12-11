package com.ssafy.tastesync.model.dao;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;

import com.ssafy.tastesync.model.dto.TripDay;

@Mapper
public interface TripDayDao {

    TripDay findById(Long dayId);

    /** day_no 순. */
    List<TripDay> findByTripId(Long tripId);

    int insertAll(List<TripDay> days);
}
