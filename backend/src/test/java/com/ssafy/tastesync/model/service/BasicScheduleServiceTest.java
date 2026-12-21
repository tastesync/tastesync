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

import com.ssafy.tastesync.config.ValidationProperties;
import com.ssafy.tastesync.model.service.route.TravelTimes;
import com.ssafy.tastesync.model.service.route.FakeRouteGateway;
import com.ssafy.tastesync.model.dto.enums.ValidationStatus;
import com.ssafy.tastesync.model.dto.response.ValidationResult;
import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.model.dao.TripDayDao;
import com.ssafy.tastesync.model.dao.TripItemDao;
import com.ssafy.tastesync.model.dto.TripDay;
import com.ssafy.tastesync.model.dto.TripItem;
import com.ssafy.tastesync.model.dto.request.ItemCreateRequest;
import com.ssafy.tastesync.model.dto.request.ItemOrderRequest;
import com.ssafy.tastesync.model.dto.request.ItemUpdateRequest;
import com.ssafy.tastesync.model.dto.response.AttractionReference;
import com.ssafy.tastesync.model.dto.response.ScheduleChangeResponse;

/**
 * 검사 순서와 오류 코드를 확인한다. 실제 저장·순서 다시 매기기는 ScheduleServiceIntegrationTest 가 DB 로 확인한다.
 */
@ExtendWith(MockitoExtension.class)
class BasicScheduleServiceTest {

    private static final Long MNO = 1L;
    private static final Long TRIP_ID = 10L;
    private static final Long DAY_ID = 100L;
    private static final Long ATTRACTION_NO = 69483L;

    @Mock
    private TripDayDao tripDayDao;
    @Mock
    private TripItemDao tripItemDao;
    @Mock
    private TripAccessService tripAccessService;
    @Mock
    private TripVersionService tripVersionService;
    @Mock
    private AttractionService attractionService;

    private BasicScheduleService scheduleService;

    @BeforeEach
    void setUp() {
        scheduleService = new BasicScheduleService(tripDayDao, tripItemDao, tripAccessService, tripVersionService,
                new DayResponseAssembler(items -> new ValidationResult(ValidationStatus.PASS, List.of()),
                        new TravelTimes(new FakeRouteGateway(), new ValidationProperties(30, 12))), attractionService);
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
    void create_unknownAttraction_throwsG001WithoutAdvance() {
        given(tripAccessService.requireDay(TRIP_ID, DAY_ID)).willReturn(day());
        willThrow(new BusinessException(ResCode.G001)).given(attractionService).getReference(ATTRACTION_NO);

        assertCode(() -> scheduleService.create(MNO, TRIP_ID, DAY_ID, attractionRequest(null, null)), ResCode.G001);
        verify(tripVersionService, never()).advance(anyLong(), anyLong());
    }

    @Test
    void create_attraction_fillsPlaceFromReference() {
        givenAttraction(new AttractionReference(ATTRACTION_NO, "성산일출봉", "제주 서귀포시 성산읍",
                new BigDecimal("33.4580"), new BigDecimal("126.9425"), 90, 5000));
        // 화면이 다른 장소명·주소·좌표를 보내도 관광지 값으로 채운다
        ItemCreateRequest request = new ItemCreateRequest(3L, ATTRACTION_NO, null, "바꾼 이름", "바꾼 주소",
                new BigDecimal("37.5"), new BigDecimal("127.0"), LocalTime.of(9, 0), null, null, " 메모 ");

        scheduleService.create(MNO, TRIP_ID, DAY_ID, request);

        TripItem item = insertedItem();
        assertThat(item.getAttractionNo()).isEqualTo(ATTRACTION_NO);
        assertThat(item.getPlaceName()).isEqualTo("성산일출봉");
        assertThat(item.getAddress()).isEqualTo("제주 서귀포시 성산읍");
        assertThat(item.getLatitude()).isEqualByComparingTo("33.4580");
        assertThat(item.getLongitude()).isEqualByComparingTo("126.9425");
        assertThat(item.getStayMinutes()).isEqualTo(90);
        assertThat(item.getCost()).isEqualTo(5000);
        assertThat(item.getVisitTime()).isEqualTo(LocalTime.of(9, 0));
        assertThat(item.getMemo()).isEqualTo("메모");
    }

    @Test
    void create_attractionWithStayAndCost_keepsRequestValues() {
        givenAttraction(new AttractionReference(ATTRACTION_NO, "성산일출봉", null, null, null, 90, 5000));

        scheduleService.create(MNO, TRIP_ID, DAY_ID, attractionRequest(30, 0));

        TripItem item = insertedItem();
        assertThat(item.getStayMinutes()).isEqualTo(30);
        assertThat(item.getCost()).isZero();
    }

    @Test
    void create_attractionOutsidePilot_leavesStayAndCostNull() {
        givenAttraction(new AttractionReference(ATTRACTION_NO, "경복궁", "서울 종로구",
                new BigDecimal("37.5796"), new BigDecimal("126.9770"), null, null));

        scheduleService.create(MNO, TRIP_ID, DAY_ID, attractionRequest(null, null));

        TripItem item = insertedItem();
        assertThat(item.getStayMinutes()).isNull();
        assertThat(item.getCost()).isNull();
    }

    @Test
    void create_attractionWithKakaoPlaceId_throwsC001WithoutLookup() {
        given(tripAccessService.requireDay(TRIP_ID, DAY_ID)).willReturn(day());
        ItemCreateRequest request = new ItemCreateRequest(3L, ATTRACTION_NO, "8155563", null, null,
                null, null, null, null, null, null);

        assertCode(() -> scheduleService.create(MNO, TRIP_ID, DAY_ID, request), ResCode.C001);
        verify(attractionService, never()).getReference(anyLong());
        verify(tripVersionService, never()).advance(anyLong(), anyLong());
    }

    @Test
    void update_attractionToCustom_clearsAttractionNo() {
        TripItem saved = new TripItem();
        saved.setItemId(7L);
        saved.setDayId(DAY_ID);
        saved.setSortOrder(1);
        saved.setAttractionNo(ATTRACTION_NO);
        saved.setPlaceName("성산일출봉");
        given(tripItemDao.findByIdAndTripId(7L, TRIP_ID)).willReturn(saved);
        given(tripDayDao.findById(DAY_ID)).willReturn(day());
        given(tripVersionService.advance(TRIP_ID, 3L)).willReturn(4L);
        ItemUpdateRequest request = new ItemUpdateRequest(3L, null, null, null, "동네 카페", null,
                null, null, null, null, null, null);

        scheduleService.update(MNO, TRIP_ID, 7L, request);

        ArgumentCaptor<TripItem> item = ArgumentCaptor.forClass(TripItem.class);
        verify(tripItemDao).update(item.capture());
        assertThat(item.getValue().getAttractionNo()).isNull();
        assertThat(item.getValue().getPlaceName()).isEqualTo("동네 카페");
        verify(attractionService, never()).getReference(anyLong());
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

    private void givenAttraction(AttractionReference reference) {
        given(tripAccessService.requireDay(TRIP_ID, DAY_ID)).willReturn(day());
        given(attractionService.getReference(ATTRACTION_NO)).willReturn(reference);
        given(tripVersionService.advance(TRIP_ID, 3L)).willReturn(4L);
        given(tripItemDao.findMaxSortOrder(DAY_ID)).willReturn(0);
    }

    private TripItem insertedItem() {
        ArgumentCaptor<TripItem> item = ArgumentCaptor.forClass(TripItem.class);
        verify(tripItemDao).insert(item.capture());
        return item.getValue();
    }

    private static ItemCreateRequest attractionRequest(Integer stayMinutes, Integer cost) {
        return new ItemCreateRequest(3L, ATTRACTION_NO, null, null, null, null, null, null, stayMinutes, cost, null);
    }

    private static ItemOrderRequest orderRequest(Long... itemIds) {
        return new ItemOrderRequest(3L, List.of(itemIds));
    }

    private static void assertCode(ThrowingCallable call, ResCode code) {
        assertThatThrownBy(call).isInstanceOf(BusinessException.class).extracting("resCode").isEqualTo(code);
    }
}
