package com.ssafy.tastesync.model.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.model.dao.TripDao;
import com.ssafy.tastesync.model.dao.TripDayDao;
import com.ssafy.tastesync.model.dao.TripItemDao;
import com.ssafy.tastesync.model.dto.Trip;
import com.ssafy.tastesync.model.dto.TripItem;
import com.ssafy.tastesync.model.dto.response.SnapshotDay;
import com.ssafy.tastesync.model.dto.response.SnapshotPlace;
import com.ssafy.tastesync.model.dto.response.TripSnapshot;

import lombok.RequiredArgsConstructor;

/**
 * 여행의 지금 일정에서 공개해도 되는 값만 복사한다. 권한은 부르는 쪽이 requireOwner 로 먼저 검사한다.
 */
@Component
@RequiredArgsConstructor
public class TripSnapshotAssembler {

    private final TripDao tripDao;
    private final TripDayDao tripDayDao;
    private final TripItemDao tripItemDao;
    private final Clock clock;

    public TripSnapshot assemble(Long tripId) {
        Trip trip = tripDao.findById(tripId);
        if (trip == null) {
            throw new BusinessException(ResCode.T001);
        }
        // 항목은 일차 순, 일차 안에서는 sort_order 순으로 온다. 묶어도 순서는 그대로다.
        Map<Long, List<TripItem>> itemsByDay = tripItemDao.findByTripId(tripId).stream()
                .collect(Collectors.groupingBy(TripItem::getDayId));
        List<SnapshotDay> days = tripDayDao.findByTripId(tripId).stream()
                .map(day -> new SnapshotDay(day.getDayNo(), day.getDate(),
                        itemsByDay.getOrDefault(day.getDayId(), List.of()).stream()
                                .map(SnapshotPlace::from)
                                .toList()))
                .toList();
        return new TripSnapshot(trip.getTitle(), trip.getStartDate(), trip.getEndDate(),
                LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS), days);
    }
}
