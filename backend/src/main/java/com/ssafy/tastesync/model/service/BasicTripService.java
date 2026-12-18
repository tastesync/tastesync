package com.ssafy.tastesync.model.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.config.TripPolicyProperties;
import com.ssafy.tastesync.model.dao.TripDao;
import com.ssafy.tastesync.model.dao.TripDayDao;
import com.ssafy.tastesync.model.dao.TripInviteDao;
import com.ssafy.tastesync.model.dao.TripItemDao;
import com.ssafy.tastesync.model.dao.TripMemberDao;
import com.ssafy.tastesync.model.dto.Trip;
import com.ssafy.tastesync.model.dto.TripDay;
import com.ssafy.tastesync.model.dto.TripDetailRow;
import com.ssafy.tastesync.model.dto.TripInvite;
import com.ssafy.tastesync.model.dto.TripItem;
import com.ssafy.tastesync.model.dto.TripMember;
import com.ssafy.tastesync.model.dto.enums.TripRole;
import com.ssafy.tastesync.model.dto.request.TripCreateRequest;
import com.ssafy.tastesync.model.dto.request.TripUpdateRequest;
import com.ssafy.tastesync.model.dto.response.DayResponse;
import com.ssafy.tastesync.model.dto.response.InviteResponse;
import com.ssafy.tastesync.model.dto.response.TripCreateResponse;
import com.ssafy.tastesync.model.dto.response.TripDetailResponse;
import com.ssafy.tastesync.model.dto.response.TripMemberResponse;
import com.ssafy.tastesync.model.dto.response.TripSummaryResponse;
import com.ssafy.tastesync.model.dto.response.TripUpdateResponse;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BasicTripService implements TripService {

    /** trips.sido_code 외래 키 이름 (schema.sql). 이 제약을 어기면 없는 시도 코드다. */
    private static final String SIDO_FK = "fk_trips_sidos";

    private final TripDao tripDao;
    private final TripDayDao tripDayDao;
    private final TripMemberDao tripMemberDao;
    private final TripItemDao tripItemDao;
    private final TripAccessService tripAccessService;
    private final TripVersionService tripVersionService;
    private final DayResponseAssembler dayResponseAssembler;
    private final TripPolicyProperties tripPolicy;
    private final TripInviteDao tripInviteDao;
    private final Clock clock;

    @Override
    @Transactional
    public TripCreateResponse create(Long mno, TripCreateRequest request) {
        int dayCount = countDays(request.startDate(), request.endDate());

        Trip trip = Trip.newTrip(mno, request.title().trim(), request.startDate(), request.endDate(),
                request.sidoCode(), request.budget());
        insertTrip(trip);

        List<TripDay> days = new ArrayList<>(dayCount);
        for (int dayNo = 1; dayNo <= dayCount; dayNo++) {
            days.add(TripDay.of(trip.getTripId(), dayNo, request.startDate().plusDays(dayNo - 1)));
        }
        tripDayDao.insertAll(days);
        tripMemberDao.insert(TripMember.of(trip.getTripId(), mno, TripRole.OWNER));

        return new TripCreateResponse(trip.getTripId());
    }

    @Override
    public List<TripSummaryResponse> getMyTrips(Long mno) {
        return tripDao.findByMno(mno).stream().map(TripSummaryResponse::from).toList();
    }

    @Override
    public TripDetailResponse getDetail(Long mno, Long tripId) {
        TripMember me = tripAccessService.requireMember(tripId, mno);

        TripDetailRow trip = tripDao.findDetailById(tripId);
        List<TripMemberResponse> members = tripMemberDao.findByTripId(tripId).stream()
                .map(TripMemberResponse::from)
                .toList();

        // 항목은 일차·순서대로 한 번에 읽어서 일차별로 나눈다. (groupingBy 는 읽은 순서를 유지한다)
        Map<Long, List<TripItem>> itemsByDay = tripItemDao.findByTripId(tripId).stream()
                .collect(Collectors.groupingBy(TripItem::getDayId));
        List<DayResponse> days = tripDayDao.findByTripId(tripId).stream()
                .map(day -> dayResponseAssembler.assemble(day, itemsByDay.getOrDefault(day.getDayId(), List.of())))
                .toList();

        TripInvite latestInvite = tripInviteDao.findLatestByTripId(tripId);
        InviteResponse invite = latestInvite == null ? null : InviteResponse.of(latestInvite,
                LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));

        return TripDetailResponse.of(trip, me.getRole(), members, invite, days);
    }

    @Override
    @Transactional
    public TripUpdateResponse update(Long mno, Long tripId, TripUpdateRequest request) {
        tripAccessService.requireOwner(tripId, mno);
        long version = tripVersionService.advance(tripId, request.expectedVersion());

        String title = request.title().trim();
        tripDao.update(tripId, title, request.budget());
        return new TripUpdateResponse(tripId, title, request.budget(), version);
    }

    @Override
    @Transactional
    public void delete(Long mno, Long tripId, Long expectedVersion) {
        tripAccessService.requireOwner(tripId, mno);
        // 다른 참여자가 방금 바꾼 일정을 보지 못한 채 지우지 않도록 version 을 확인한다.
        tripVersionService.advance(tripId, expectedVersion);
        tripDao.delete(tripId);
    }

    /** 시작일부터 종료일까지의 일수. 시작일이 늦으면 T004, 최대 일수를 넘으면 C001. */
    private int countDays(LocalDate startDate, LocalDate endDate) {
        if (startDate.isAfter(endDate)) {
            throw new BusinessException(ResCode.T004);
        }
        long dayCount = ChronoUnit.DAYS.between(startDate, endDate) + 1;
        if (dayCount > tripPolicy.maxTripDays()) {
            throw new BusinessException(ResCode.C001);
        }
        return (int) dayCount;
    }

    private void insertTrip(Trip trip) {
        try {
            tripDao.insert(trip);
        } catch (DataIntegrityViolationException e) {
            // 시도 코드의 외래 키를 어긴 경우만 G002 로 바꾼다. 다른 제약 위반은 그대로 C999 로 둔다.
            if (String.valueOf(e.getMostSpecificCause().getMessage()).contains(SIDO_FK)) {
                throw new BusinessException(ResCode.G002);
            }
            throw e;
        }
    }
}
