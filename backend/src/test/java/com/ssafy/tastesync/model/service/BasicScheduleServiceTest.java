package com.ssafy.tastesync.model.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.model.dao.TripDayDao;
import com.ssafy.tastesync.model.dao.TripItemDao;
import com.ssafy.tastesync.model.dto.TripDay;
import com.ssafy.tastesync.model.dto.TripItem;
import com.ssafy.tastesync.model.dto.request.ItemCreateRequest;
import com.ssafy.tastesync.model.dto.request.ItemOrderRequest;
import com.ssafy.tastesync.model.dto.response.ScheduleChangeResponse;

/**
 * 검사 순서와 오류 코드를 확인한다. 실제 저장·순서 다시 매기기는 ScheduleServiceIntegrationTest 가 DB 로 확인한다.
 */
@ExtendWith(MockitoExtension.class)
class BasicScheduleServiceTest {

    private static final Long MNO = 1L;
    private static final Long TRIP_ID = 10L;
    private static final Long DAY_ID = 100L;

    @Mock
    private TripDayDao tripDayDao;
    @Mock
    private TripItemDao tripItemDao;
    @Mock
    private TripAccessService tripAccessService;
    @Mock
    private TripVersionService tripVersionService;

    private BasicScheduleService scheduleService;

    @BeforeEach
    void setUp() {
        scheduleService = new BasicScheduleService(tripDayDao, tripItemDao, tripAccessService, tripVersionService,
                new DayResponseAssembler());
    }

    @Test
    void create_memberCheckThenAdvanceThenInsertAtEnd() {
        given(tripAccessService.requireDay(TRIP_ID, DAY_ID)).willReturn(day());
        given(tripVersionService.advance(TRIP_ID, 3L)).willReturn(4L);
        given(tripItemDao.findMaxSortOrder(DAY_ID)).willReturn(2);

        ScheduleChangeResponse response = scheduleService.create(MNO, TRIP_ID, DAY_ID, createRequest("  성산일출봉 "));

        assertThat(response.version()).isEqualTo(4L);
        assertThat(response.days()).hasSize(1);
        InOrder order = inOrder(tripAccessService, tripVersionService, tripItemDao);
        order.verify(tripAccessService).requireMember(TRIP_ID, MNO);
        order.verify(tripVersionService).advance(TRIP_ID, 3L);
        ArgumentCaptor<TripItem> item = ArgumentCaptor.forClass(TripItem.class);
        order.verify(tripItemDao).insert(item.capture());
        assertThat(item.getValue().getSortOrder()).isEqualTo(3);
        assertThat(item.getValue().getPlaceName()).isEqualTo("성산일출봉");
        assertThat(item.getValue().getMemo()).isNull();
    }

    @Test
    void create_notMember_throwsWithoutAdvance() {
        willThrow(new BusinessException(ResCode.A004)).given(tripAccessService).requireMember(TRIP_ID, MNO);

        assertCode(() -> scheduleService.create(MNO, TRIP_ID, DAY_ID, createRequest("성산일출봉")), ResCode.A004);
        verify(tripVersionService, never()).advance(anyLong(), anyLong());
    }

    @Test
    void create_otherTripDay_throwsT002() {
        willThrow(new BusinessException(ResCode.T002)).given(tripAccessService).requireDay(TRIP_ID, DAY_ID);

        assertCode(() -> scheduleService.create(MNO, TRIP_ID, DAY_ID, createRequest("성산일출봉")), ResCode.T002);
        verify(tripItemDao, never()).insert(any());
    }

    @Test
    void create_blankPlaceName_throwsC001WithoutAdvance() {
        given(tripAccessService.requireDay(TRIP_ID, DAY_ID)).willReturn(day());

        assertCode(() -> scheduleService.create(MNO, TRIP_ID, DAY_ID, createRequest("  ")), ResCode.C001);
        verify(tripVersionService, never()).advance(anyLong(), anyLong());
    }

    @Test
    void create_onlyLatitude_throwsC001() {
        given(tripAccessService.requireDay(TRIP_ID, DAY_ID)).willReturn(day());
        ItemCreateRequest request = new ItemCreateRequest(3L, null, null, "카페", null,
                new BigDecimal("33.4"), null, null, null, null, null);

        assertCode(() -> scheduleService.create(MNO, TRIP_ID, DAY_ID, request), ResCode.C001);
    }

    @Test
    void create_attractionBeforeIntegration_throwsG001() {
        given(tripAccessService.requireDay(TRIP_ID, DAY_ID)).willReturn(day());
        ItemCreateRequest request = new ItemCreateRequest(3L, 125266L, null, null, null,
                null, null, null, null, null, null);

        assertCode(() -> scheduleService.create(MNO, TRIP_ID, DAY_ID, request), ResCode.G001);
    }

    @Test
    void create_oldVersion_throwsT007WithoutInsert() {
        given(tripAccessService.requireDay(TRIP_ID, DAY_ID)).willReturn(day());
        willThrow(new BusinessException(ResCode.T007)).given(tripVersionService).advance(TRIP_ID, 3L);

        assertCode(() -> scheduleService.create(MNO, TRIP_ID, DAY_ID, createRequest("성산일출봉")), ResCode.T007);
        verify(tripItemDao, never()).insert(any());
    }

    @Test
    void deleteItem_otherTripItem_throwsT003WithoutAdvance() {
        given(tripItemDao.findByIdAndTripId(7L, TRIP_ID)).willReturn(null);

        assertCode(() -> scheduleService.deleteItem(MNO, TRIP_ID, 7L, 3L), ResCode.T003);
        verify(tripVersionService, never()).advance(anyLong(), anyLong());
    }

    @Test
    void changeOrder_duplicateId_throwsT005() {
        givenDayItems(1L, 2L, 3L);

        assertCode(() -> scheduleService.changeOrder(MNO, TRIP_ID, DAY_ID, orderRequest(1L, 1L, 2L)), ResCode.T005);
        verify(tripItemDao, never()).updateSortOrder(anyLong(), anyInt());
    }

    @Test
    void changeOrder_missingId_throwsT005() {
        givenDayItems(1L, 2L, 3L);

        assertCode(() -> scheduleService.changeOrder(MNO, TRIP_ID, DAY_ID, orderRequest(3L, 1L)), ResCode.T005);
    }

    @Test
    void changeOrder_otherDayId_throwsT005() {
        givenDayItems(1L, 2L, 3L);

        assertCode(() -> scheduleService.changeOrder(MNO, TRIP_ID, DAY_ID, orderRequest(3L, 1L, 99L)), ResCode.T005);
    }

    @Test
    void changeOrder_emptyDayEmptyList_passes() {
        given(tripAccessService.requireDay(TRIP_ID, DAY_ID)).willReturn(day());
        given(tripVersionService.advance(TRIP_ID, 3L)).willReturn(4L);
        given(tripItemDao.findByDayId(DAY_ID)).willReturn(List.of());

        assertThat(scheduleService.changeOrder(MNO, TRIP_ID, DAY_ID, orderRequest()).version()).isEqualTo(4L);
    }

    @Test
    void changeOrder_newOrder_updatesEachSortOrder() {
        givenDayItems(1L, 2L, 3L);

        scheduleService.changeOrder(MNO, TRIP_ID, DAY_ID, orderRequest(3L, 1L, 2L));

        verify(tripItemDao).updateSortOrder(3L, 1);
        verify(tripItemDao).updateSortOrder(1L, 2);
        verify(tripItemDao).updateSortOrder(2L, 3);
    }

    private void givenDayItems(Long... itemIds) {
        given(tripAccessService.requireDay(TRIP_ID, DAY_ID)).willReturn(day());
        given(tripVersionService.advance(TRIP_ID, 3L)).willReturn(4L);
        List<TripItem> items = new ArrayList<>();
        for (int i = 0; i < itemIds.length; i++) {
            TripItem item = new TripItem();
            item.setItemId(itemIds[i]);
            item.setDayId(DAY_ID);
            item.setSortOrder(i + 1);
            item.setPlaceName("장소" + i);
            items.add(item);
        }
        given(tripItemDao.findByDayId(DAY_ID)).willReturn(items);
    }

    private static TripDay day() {
        TripDay day = TripDay.of(TRIP_ID, 1, LocalDate.of(2026, 12, 24));
        day.setDayId(DAY_ID);
        return day;
    }

    private static ItemCreateRequest createRequest(String placeName) {
        return new ItemCreateRequest(3L, null, null, placeName, null, new BigDecimal("33.45806"),
                new BigDecimal("126.94250"), LocalTime.of(9, 30), 90, 5000, " ");
    }

    private static ItemOrderRequest orderRequest(Long... itemIds) {
        return new ItemOrderRequest(3L, List.of(itemIds));
    }

    private static void assertCode(ThrowingCallable call, ResCode code) {
        assertThatThrownBy(call).isInstanceOf(BusinessException.class).extracting("resCode").isEqualTo(code);
    }
}
