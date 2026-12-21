package com.ssafy.tastesync.model.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.sql.SQLIntegrityConstraintViolationException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import com.ssafy.tastesync.config.ValidationProperties;
import com.ssafy.tastesync.model.service.route.TravelTimes;
import com.ssafy.tastesync.model.service.route.FakeRouteGateway;
import com.ssafy.tastesync.model.dto.enums.ValidationStatus;
import com.ssafy.tastesync.model.dto.response.ValidationResult;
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
import com.ssafy.tastesync.model.dto.response.TripDetailResponse;
import com.ssafy.tastesync.model.dto.response.TripUpdateResponse;

@ExtendWith(MockitoExtension.class)
class BasicTripServiceTest {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final Long MNO = 1L;
    private static final Long TRIP_ID = 10L;
    private static final LocalDate START = LocalDate.of(2026, 12, 24);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 16, 10, 0);

    @Mock
    private TripDao tripDao;
    @Mock
    private TripDayDao tripDayDao;
    @Mock
    private TripMemberDao tripMemberDao;
    @Mock
    private TripItemDao tripItemDao;
    @Mock
    private TripAccessService tripAccessService;
    @Mock
    private TripVersionService tripVersionService;
    @Mock
    private TripInviteDao tripInviteDao;

    private BasicTripService tripService;

    @BeforeEach
    void setUp() {
        tripService = new BasicTripService(tripDao, tripDayDao, tripMemberDao, tripItemDao, tripAccessService,
                tripVersionService, new DayResponseAssembler(items -> new ValidationResult(ValidationStatus.PASS, List.of()),
                        new TravelTimes(new FakeRouteGateway(), new ValidationProperties(30, 12))),
                new TripPolicyProperties(6, 24, 8, 10), tripInviteDao, Clock.fixed(NOW.atZone(KST).toInstant(), KST));
    }

    @Test
    void create_threeDays_savesTripDaysAndOwner() {
        willAnswer(invocation -> {
            invocation.<Trip>getArgument(0).setTripId(TRIP_ID);
            return 1;
        }).given(tripDao).insert(any(Trip.class));

        Long tripId = tripService.create(MNO, createRequest(START, START.plusDays(2))).tripId();

        assertThat(tripId).isEqualTo(TRIP_ID);
        ArgumentCaptor<Trip> trip = ArgumentCaptor.forClass(Trip.class);
        verify(tripDao).insert(trip.capture());
        assertThat(trip.getValue().getTitle()).isEqualTo("제주 여행");
        assertThat(trip.getValue().getVersion()).isZero();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<TripDay>> days = ArgumentCaptor.forClass(List.class);
        verify(tripDayDao).insertAll(days.capture());
        assertThat(days.getValue()).extracting(TripDay::getDayNo).containsExactly(1, 2, 3);
        assertThat(days.getValue()).extracting(TripDay::getDate)
                .containsExactly(START, START.plusDays(1), START.plusDays(2));
        assertThat(days.getValue()).allMatch(day -> TRIP_ID.equals(day.getTripId()));

        ArgumentCaptor<TripMember> owner = ArgumentCaptor.forClass(TripMember.class);
        verify(tripMemberDao).insert(owner.capture());
        assertThat(owner.getValue().getMno()).isEqualTo(MNO);
        assertThat(owner.getValue().getRole()).isEqualTo(TripRole.OWNER);
    }

    @Test
    void create_sameStartAndEnd_savesOneDay() {
        tripService.create(MNO, createRequest(START, START));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<TripDay>> days = ArgumentCaptor.forClass(List.class);
        verify(tripDayDao).insertAll(days.capture());
        assertThat(days.getValue()).hasSize(1);
    }

    @Test
    void create_startAfterEnd_throwsT004() {
        assertCode(() -> tripService.create(MNO, createRequest(START, START.minusDays(1))), ResCode.T004);
        verify(tripDao, never()).insert(any());
    }

    @Test
    void create_tenDays_succeeds() {
        tripService.create(MNO, createRequest(START, START.plusDays(9)));

        verify(tripDao).insert(any(Trip.class));
    }

    @Test
    void create_elevenDays_throwsC001() {
        assertCode(() -> tripService.create(MNO, createRequest(START, START.plusDays(10))), ResCode.C001);
        verify(tripDao, never()).insert(any());
    }

    @Test
    void create_unknownSido_throwsG002() {
        willThrow(new DataIntegrityViolationException("insert", new SQLIntegrityConstraintViolationException(
                "Cannot add or update a child row: a foreign key constraint fails (CONSTRAINT `fk_trips_sidos` ...)")))
                .given(tripDao).insert(any(Trip.class));

        assertCode(() -> tripService.create(MNO, createRequest(START, START)), ResCode.G002);
    }

    @Test
    void create_otherConstraint_rethrows() {
        willThrow(new DataIntegrityViolationException("insert", new SQLIntegrityConstraintViolationException(
                "a foreign key constraint fails (CONSTRAINT `fk_trips_members` ...)")))
                .given(tripDao).insert(any(Trip.class));

        assertThatThrownBy(() -> tripService.create(MNO, createRequest(START, START)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void getDetail_notMember_throwsA004() {
        given(tripAccessService.requireMember(TRIP_ID, MNO)).willThrow(new BusinessException(ResCode.A004));

        assertCode(() -> tripService.getDetail(MNO, TRIP_ID), ResCode.A004);
        verify(tripDao, never()).findDetailById(anyLong());
    }

    @Test
    void getDetail_member_groupsItemsByDay() {
        given(tripAccessService.requireMember(TRIP_ID, MNO)).willReturn(TripMember.of(TRIP_ID, MNO, TripRole.MEMBER));
        TripDetailRow row = new TripDetailRow();
        row.setTripId(TRIP_ID);
        row.setVersion(5L);
        row.setSidoName("제주도");
        given(tripDao.findDetailById(TRIP_ID)).willReturn(row);
        given(tripDayDao.findByTripId(TRIP_ID)).willReturn(List.of(day(100L, 1), day(101L, 2)));
        given(tripItemDao.findByTripId(TRIP_ID)).willReturn(List.of(item(1L, 100L, 3000), item(2L, 100L, 2000)));

        TripDetailResponse detail = tripService.getDetail(MNO, TRIP_ID);

        assertThat(detail.version()).isEqualTo(5L);
        assertThat(detail.myRole()).isEqualTo(TripRole.MEMBER);
        assertThat(detail.days()).hasSize(2);
        assertThat(detail.days().get(0).items()).extracting("itemId").containsExactly(1L, 2L);
        assertThat(detail.days().get(0).totalCost()).isEqualTo(5000);
        assertThat(detail.days().get(1).items()).isEmpty();
        assertThat(detail.invite()).isNull();
    }

    @Test
    void getDetail_latestInviteExpired_returnsItWithExpiredFlag() {
        given(tripAccessService.requireMember(TRIP_ID, MNO)).willReturn(TripMember.of(TRIP_ID, MNO, TripRole.MEMBER));
        given(tripDao.findDetailById(TRIP_ID)).willReturn(new TripDetailRow());
        given(tripInviteDao.findLatestByTripId(TRIP_ID))
                .willReturn(TripInvite.of(TRIP_ID, "JEJU4K9X", NOW.minusMinutes(1), MNO));

        TripDetailResponse detail = tripService.getDetail(MNO, TRIP_ID);

        assertThat(detail.invite().code()).isEqualTo("JEJU4K9X");
        assertThat(detail.invite().expired()).isTrue();
    }

    @Test
    void update_owner_advancesVersionThenUpdates() {
        given(tripVersionService.advance(TRIP_ID, 3L)).willReturn(4L);

        TripUpdateResponse response = tripService.update(MNO, TRIP_ID, new TripUpdateRequest(" 새 제목 ", 1000, 3L));

        assertThat(response.version()).isEqualTo(4L);
        assertThat(response.title()).isEqualTo("새 제목");
        InOrder order = inOrder(tripAccessService, tripVersionService, tripDao);
        order.verify(tripAccessService).requireOwner(TRIP_ID, MNO);
        order.verify(tripVersionService).advance(TRIP_ID, 3L);
        order.verify(tripDao).update(TRIP_ID, "새 제목", 1000);
    }

    @Test
    void update_notOwner_throwsA004() {
        given(tripAccessService.requireOwner(TRIP_ID, MNO)).willThrow(new BusinessException(ResCode.A004));

        assertCode(() -> tripService.update(MNO, TRIP_ID, new TripUpdateRequest("제목", null, 0L)), ResCode.A004);
        verify(tripVersionService, never()).advance(anyLong(), anyLong());
        verify(tripDao, never()).update(anyLong(), anyString(), any());
    }

    @Test
    void update_oldVersion_throwsConflict() {
        given(tripVersionService.advance(TRIP_ID, 2L)).willThrow(new BusinessException(ResCode.T007));

        assertCode(() -> tripService.update(MNO, TRIP_ID, new TripUpdateRequest("제목", null, 2L)), ResCode.T007);
        verify(tripDao, never()).update(anyLong(), anyString(), any());
    }

    @Test
    void delete_owner_advancesVersionThenDeletes() {
        tripService.delete(MNO, TRIP_ID, 3L);

        InOrder order = inOrder(tripAccessService, tripVersionService, tripDao);
        order.verify(tripAccessService).requireOwner(TRIP_ID, MNO);
        order.verify(tripVersionService).advance(TRIP_ID, 3L);
        order.verify(tripDao).delete(TRIP_ID);
    }

    @Test
    void delete_oldVersion_throwsConflict() {
        given(tripVersionService.advance(TRIP_ID, 2L)).willThrow(new BusinessException(ResCode.T007));

        assertCode(() -> tripService.delete(MNO, TRIP_ID, 2L), ResCode.T007);
        verify(tripDao, never()).delete(anyLong());
    }

    private TripCreateRequest createRequest(LocalDate startDate, LocalDate endDate) {
        return new TripCreateRequest(" 제주 여행 ", startDate, endDate, 39, 500000);
    }

    private TripDay day(Long dayId, int dayNo) {
        TripDay day = TripDay.of(TRIP_ID, dayNo, START.plusDays(dayNo - 1));
        day.setDayId(dayId);
        return day;
    }

    private TripItem item(Long itemId, Long dayId, Integer cost) {
        TripItem item = new TripItem();
        item.setItemId(itemId);
        item.setDayId(dayId);
        item.setCost(cost);
        return item;
    }

    private void assertCode(Runnable call, ResCode code) {
        assertThatThrownBy(call::run).isInstanceOf(BusinessException.class)
                .extracting("resCode").isEqualTo(code);
    }
}
