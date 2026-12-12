package com.ssafy.tastesync.model.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.model.dao.TripDayDao;
import com.ssafy.tastesync.model.dao.TripItemDao;
import com.ssafy.tastesync.model.dto.TripDay;
import com.ssafy.tastesync.model.dto.TripItem;
import com.ssafy.tastesync.model.dto.request.ItemCreateRequest;
import com.ssafy.tastesync.model.dto.request.ItemFields;
import com.ssafy.tastesync.model.dto.request.ItemOrderRequest;
import com.ssafy.tastesync.model.dto.request.ItemUpdateRequest;
import com.ssafy.tastesync.model.dto.response.DayResponse;
import com.ssafy.tastesync.model.dto.response.ScheduleChangeResponse;
import com.ssafy.tastesync.model.dto.response.ScheduleItem;

import lombok.RequiredArgsConstructor;

/**
 * 처리 순서는 모두 같다: 참여자 검사 → 일차·항목이 이 여행 것인지 검사 → 요청 값 검사 → advance → 편집.
 * 한 일차의 sort_order 는 항상 1부터 빈틈없이 이어지게 유지한다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BasicScheduleService implements ScheduleService {

    private final TripDayDao tripDayDao;
    private final TripItemDao tripItemDao;
    private final TripAccessService tripAccessService;
    private final TripVersionService tripVersionService;
    private final DayResponseAssembler dayResponseAssembler;

    @Override
    @Transactional
    public ScheduleChangeResponse create(Long mno, Long tripId, Long dayId, ItemCreateRequest request) {
        tripAccessService.requireMember(tripId, mno);
        TripDay day = tripAccessService.requireDay(tripId, dayId);
        checkFields(request);
        long version = tripVersionService.advance(tripId, request.expectedVersion());

        TripItem item = new TripItem();
        item.setDayId(dayId);
        item.setSortOrder(tripItemDao.findMaxSortOrder(dayId) + 1);
        copyFields(request, item);
        tripItemDao.insert(item);

        return new ScheduleChangeResponse(version, List.of(dayResponse(day)));
    }

    @Override
    @Transactional
    public ScheduleChangeResponse update(Long mno, Long tripId, Long itemId, ItemUpdateRequest request) {
        tripAccessService.requireMember(tripId, mno);
        TripItem item = requireItem(tripId, itemId);
        TripDay fromDay = tripDayDao.findById(item.getDayId());
        boolean moving = request.dayId() != null && !request.dayId().equals(item.getDayId());
        TripDay toDay = moving ? tripAccessService.requireDay(tripId, request.dayId()) : fromDay;
        checkFields(request);
        long version = tripVersionService.advance(tripId, request.expectedVersion());

        if (moving) {
            item.setDayId(toDay.getDayId());
            item.setSortOrder(tripItemDao.findMaxSortOrder(toDay.getDayId()) + 1);
        }
        copyFields(request, item);
        tripItemDao.update(item);

        if (!moving) {
            return new ScheduleChangeResponse(version, List.of(dayResponse(fromDay)));
        }
        renumber(fromDay.getDayId());
        List<DayResponse> days = Stream.of(fromDay, toDay)
                .sorted(Comparator.comparing(TripDay::getDayNo))
                .map(this::dayResponse)
                .toList();
        return new ScheduleChangeResponse(version, days);
    }

    @Override
    @Transactional
    public ScheduleChangeResponse deleteItem(Long mno, Long tripId, Long itemId, Long expectedVersion) {
        tripAccessService.requireMember(tripId, mno);
        TripItem item = requireItem(tripId, itemId);
        long version = tripVersionService.advance(tripId, expectedVersion);

        tripItemDao.delete(itemId);
        renumber(item.getDayId());

        return new ScheduleChangeResponse(version, List.of(dayResponse(tripDayDao.findById(item.getDayId()))));
    }

    @Override
    @Transactional
    public ScheduleChangeResponse changeOrder(Long mno, Long tripId, Long dayId, ItemOrderRequest request) {
        tripAccessService.requireMember(tripId, mno);
        TripDay day = tripAccessService.requireDay(tripId, dayId);
        long version = tripVersionService.advance(tripId, request.expectedVersion());

        // 순서 검사는 advance 뒤에 한다. 그 사이에 다른 요청이 항목을 바꿀 수 없어서(advance 가 여행 행을 잠근다) 지금 목록이 확정이다.
        List<TripItem> items = tripItemDao.findByDayId(dayId);
        List<Long> newOrder = request.itemIds();
        Set<Long> current = new HashSet<>(items.stream().map(TripItem::getItemId).toList());
        if (newOrder.size() != items.size() || !current.equals(new HashSet<>(newOrder))) {
            throw new BusinessException(ResCode.T005);
        }
        for (int i = 0; i < newOrder.size(); i++) {
            tripItemDao.updateSortOrder(newOrder.get(i), i + 1);
        }

        return new ScheduleChangeResponse(version, List.of(dayResponse(day)));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public DayResponse replaceDay(Long tripId, Long dayId, List<ScheduleItem> items) {
        tripItemDao.deleteByDayId(dayId);
        if (!items.isEmpty()) {
            List<TripItem> rows = new ArrayList<>(items.size());
            for (int i = 0; i < items.size(); i++) {
                rows.add(toTripItem(dayId, i + 1, items.get(i)));
            }
            tripItemDao.insertAll(rows);
        }
        return dayResponse(tripDayDao.findById(dayId));
    }

    /** 항목이 이 여행에 속하는지 검사한다. 없거나 다른 여행의 항목이면 T003. */
    private TripItem requireItem(Long tripId, Long itemId) {
        TripItem item = tripItemDao.findByIdAndTripId(itemId, tripId);
        if (item == null) {
            throw new BusinessException(ResCode.T003);
        }
        return item;
    }

    /**
     * 직접 입력한 항목은 장소명이 꼭 있어야 하고, 좌표는 둘 다 있거나 둘 다 없어야 한다. 어기면 C001.
     * TODO(4일차 연동): 관광지 항목은 B 의 AttractionService.getReference 로 장소명·주소·좌표를 채우고,
     *  체류 시간·비용이 비어 있으면 기본값으로 채운다. 연동 전까지는 관광지 항목을 받지 않는다(G001).
     */
    private void checkFields(ItemFields fields) {
        if (fields.attractionNo() != null) {
            throw new BusinessException(ResCode.G001);
        }
        if (isBlank(fields.placeName())) {
            throw new BusinessException(ResCode.C001);
        }
        if ((fields.latitude() == null) != (fields.longitude() == null)) {
            throw new BusinessException(ResCode.C001);
        }
    }

    /** 요청 값을 항목에 옮긴다. 글자는 앞뒤 공백을 지우고, 빈 글자는 null 로 저장한다. */
    private static void copyFields(ItemFields fields, TripItem item) {
        item.setAttractionNo(fields.attractionNo());
        item.setKakaoPlaceId(trimToNull(fields.kakaoPlaceId()));
        item.setPlaceName(fields.placeName().trim());
        item.setAddress(trimToNull(fields.address()));
        item.setLatitude(fields.latitude());
        item.setLongitude(fields.longitude());
        item.setVisitTime(fields.visitTime());
        item.setStayMinutes(fields.stayMinutes());
        item.setCost(fields.cost());
        item.setMemo(trimToNull(fields.memo()));
    }

    /** 일차 항목의 순서를 1부터 다시 매긴다. 이미 맞는 항목은 건드리지 않는다. */
    private void renumber(Long dayId) {
        List<TripItem> items = tripItemDao.findByDayId(dayId);
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getSortOrder() != i + 1) {
                tripItemDao.updateSortOrder(items.get(i).getItemId(), i + 1);
            }
        }
    }

    private DayResponse dayResponse(TripDay day) {
        return dayResponseAssembler.assemble(day, tripItemDao.findByDayId(day.getDayId()));
    }

    /** 방장 확정이 넘긴 값으로 항목을 만든다. 메모와 카카오 장소 ID 는 없다. */
    private static TripItem toTripItem(Long dayId, int sortOrder, ScheduleItem source) {
        TripItem item = new TripItem();
        item.setDayId(dayId);
        item.setSortOrder(sortOrder);
        item.setAttractionNo(source.attractionNo());
        item.setPlaceName(source.placeName());
        item.setAddress(source.address());
        item.setLatitude(source.latitude());
        item.setLongitude(source.longitude());
        item.setVisitTime(source.visitTime());
        item.setStayMinutes(source.stayMinutes());
        item.setCost(source.cost());
        return item;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String trimToNull(String value) {
        return isBlank(value) ? null : value.trim();
    }
}
