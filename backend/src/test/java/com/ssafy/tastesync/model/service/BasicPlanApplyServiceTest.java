package com.ssafy.tastesync.model.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.lang.reflect.Constructor;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.config.ValidationProperties;
import com.ssafy.tastesync.model.dto.enums.RuleCode;
import com.ssafy.tastesync.model.dto.enums.Severity;
import com.ssafy.tastesync.model.dto.enums.ValidationStatus;
import com.ssafy.tastesync.model.dto.request.AiPlanStart;
import com.ssafy.tastesync.model.dto.request.PlanApplyItem;
import com.ssafy.tastesync.model.dto.request.PlanApplyRequest;
import com.ssafy.tastesync.model.dto.response.AttractionReference;
import com.ssafy.tastesync.model.dto.response.DayResponse;
import com.ssafy.tastesync.model.dto.response.ScheduleChangeResponse;
import com.ssafy.tastesync.model.dto.response.ScheduleItem;
import com.ssafy.tastesync.model.dto.response.ValidationIssue;
import com.ssafy.tastesync.model.dto.response.ValidationResult;
import com.ssafy.tastesync.model.service.route.FakeRouteGateway;
import com.ssafy.tastesync.model.service.route.TravelTimes;
import com.ssafy.tastesync.model.service.validation.ValidationService;

/**
 * 교류도 4-20 순서와 명세 F11·UC-17 예외. 관광지는 201~204 (204 만 비용 null).
 */
class BasicPlanApplyServiceTest {

    private static final Long MNO = 1L;
    private static final Long TRIP_ID = 10L;
    private static final Long DAY_ID = 100L;
    private static final ValidationResult PASS = new ValidationResult(ValidationStatus.PASS, List.of());

    private final TripAccessService tripAccessService = mock(TripAccessService.class);
    private final AttractionService attractionService = mock(AttractionService.class);
    private final ValidationService validationService = mock(ValidationService.class);
    private final TripVersionService tripVersionService = mock(TripVersionService.class);
    private final ScheduleService scheduleService = mock(ScheduleService.class);
    private final BasicPlanApplyService service = new BasicPlanApplyService(tripAccessService, attractionService,
            validationService, tripVersionService, scheduleService,
            new TravelTimes(new FakeRouteGateway(), new ValidationProperties(30, 12)));

    private final DayResponse replaced = new DayResponse(DAY_ID, 2, LocalDate.of(2026, 12, 25), List.of(), 0, false, PASS, List.of());

    @BeforeEach
    void setUp() {
        given(attractionService.getReference(anyLong())).willAnswer(call -> {
            Long no = call.getArgument(0);
            return new AttractionReference(no, "DB장소" + no, "제주 주소 " + no, new BigDecimal("33.4"),
                    new BigDecimal("126.5"), 90, no == 204 ? null : 5000);
        });
        given(validationService.validateDay(any())).willReturn(PASS);
        given(tripVersionService.advance(TRIP_ID, 3L)).willReturn(4L);
        given(scheduleService.replaceDay(eq(TRIP_ID), eq(DAY_ID), any())).willReturn(replaced);
    }

    @Test
    void apply_success_fillsDbValuesAndReplacesDay() {
        ScheduleChangeResponse response = service.apply(MNO, TRIP_ID, DAY_ID, request(201, 202, 203, 204));

        assertThat(response.version()).isEqualTo(4L);
        assertThat(response.days()).containsExactly(replaced);
        List<ScheduleItem> items = replacedItems();
        assertThat(items).extracting(ScheduleItem::sortOrder).containsExactly(1, 2, 3, 4);
        assertThat(items).extracting(ScheduleItem::attractionNo).containsExactly(201L, 202L, 203L, 204L);
        ScheduleItem first = items.getFirst();
        assertThat(first.itemId()).isNull();
        assertThat(first.placeName()).isEqualTo("DB장소201");
        assertThat(first.address()).isEqualTo("제주 주소 201");
        assertThat(first.latitude()).isEqualByComparingTo("33.4");
        assertThat(first.cost()).isEqualTo(5000);
        assertThat(first.visitTime()).isEqualTo(LocalTime.of(9, 0));
        assertThat(first.stayMinutes()).isEqualTo(60);
        assertThat(items.getLast().cost()).isNull();
    }

    @Test
    void apply_withStart_savedAsFirstItemWithDepartureTime() {
        // 출발지는 첫 장소(33.4) 북쪽 0.05도. 직선거리 30km/h 로 12분 → 09:00 도착이면 08:48, 5분 단위로 내려 08:45 출발
        AiPlanStart start = new AiPlanStart("애월 숙소", new BigDecimal("33.45"), new BigDecimal("126.5"));

        service.apply(MNO, TRIP_ID, DAY_ID, new PlanApplyRequest(3L, request(201, 202, 203, 204).items(), start));

        List<ScheduleItem> items = replacedItems();
        assertThat(items).extracting(ScheduleItem::attractionNo).containsExactly(null, 201L, 202L, 203L, 204L);
        ScheduleItem first = items.getFirst();
        assertThat(first.placeName()).isEqualTo("애월 숙소");
        assertThat(first.latitude()).isEqualByComparingTo("33.45");
        assertThat(first.visitTime()).isEqualTo(LocalTime.of(8, 45));
        assertThat(first.stayMinutes()).isNull();
        assertThat(first.cost()).isZero();
    }

    @Test
    void apply_followsSequenceOfFigure4_20() {
        service.apply(MNO, TRIP_ID, DAY_ID, request(201, 202, 203, 204));

        InOrder order = inOrder(tripAccessService, attractionService, validationService, tripVersionService,
                scheduleService);
        order.verify(tripAccessService).requireOwner(TRIP_ID, MNO);
        order.verify(tripAccessService).requireDay(TRIP_ID, DAY_ID);
        order.verify(attractionService).getReference(201L);
        order.verify(validationService).validateDay(any());
        order.verify(tripVersionService).advance(TRIP_ID, 3L);
        order.verify(scheduleService).replaceDay(eq(TRIP_ID), eq(DAY_ID), any());
    }

    @Test
    void apply_notOwner_A004_nothingElse() {
        willThrow(new BusinessException(ResCode.A004)).given(tripAccessService).requireOwner(TRIP_ID, MNO);

        assertResCode(ResCode.A004);
        verifyNoInteractions(attractionService, validationService, tripVersionService, scheduleService);
    }

    @Test
    void apply_dayOfOtherTrip_T002_nothingElse() {
        willThrow(new BusinessException(ResCode.T002)).given(tripAccessService).requireDay(TRIP_ID, DAY_ID);

        assertResCode(ResCode.T002);
        verifyNoInteractions(attractionService, validationService, tripVersionService, scheduleService);
    }

    @Test
    void apply_unknownAttraction_G001_noValidationNoVersion() {
        given(attractionService.getReference(203L)).willThrow(new BusinessException(ResCode.G001));

        assertResCode(ResCode.G001);
        verifyNoInteractions(validationService, tripVersionService, scheduleService);
    }

    @Test
    void apply_validationError_I004_withResultAndNoChange() {
        ValidationResult errors = new ValidationResult(ValidationStatus.HAS_ERRORS, List.of(
                new ValidationIssue(RuleCode.TIME_OVERLAP, Severity.ERROR, 2, "앞 일정과 시간이 겹쳐요")));
        given(validationService.validateDay(any())).willReturn(errors);

        assertThatThrownBy(() -> service.apply(MNO, TRIP_ID, DAY_ID, request(201, 202, 203, 204)))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getResCode()).isEqualTo(ResCode.I004);
                    assertThat(e.getDetail()).isEqualTo(errors);
                });
        verifyNoInteractions(tripVersionService, scheduleService);
    }

    @Test
    void apply_warningsOnly_applied() {
        given(validationService.validateDay(any())).willReturn(new ValidationResult(ValidationStatus.HAS_WARNINGS,
                List.of(new ValidationIssue(RuleCode.DAY_TOO_LONG, Severity.WARNING, null, "하루 체류 시간이 12시간을 넘어요"))));

        assertThat(service.apply(MNO, TRIP_ID, DAY_ID, request(201, 202, 203, 204)).version()).isEqualTo(4L);
        verify(scheduleService).replaceDay(eq(TRIP_ID), eq(DAY_ID), any());
    }

    @Test
    void apply_staleVersion_T007_noReplace() {
        given(tripVersionService.advance(TRIP_ID, 3L)).willThrow(new BusinessException(ResCode.T007));

        assertResCode(ResCode.T007);
        verify(scheduleService, never()).replaceDay(any(), any(), any());
    }

    @Test
    void apply_isTransactional() throws NoSuchMethodException {
        assertThat(BasicPlanApplyService.class
                .getMethod("apply", Long.class, Long.class, Long.class, PlanApplyRequest.class)
                .isAnnotationPresent(Transactional.class)).isTrue();
    }

    @Test
    void basicPlanApplyService_doesNotDependOnAi() {
        Constructor<?> constructor = BasicPlanApplyService.class.getDeclaredConstructors()[0];
        assertThat(Arrays.stream(constructor.getParameterTypes()).map(Class::getName))
                .noneMatch(name -> name.contains(".ai."));
    }

    private void assertResCode(ResCode expected) {
        assertThatThrownBy(() -> service.apply(MNO, TRIP_ID, DAY_ID, request(201, 202, 203, 204)))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getResCode()).isEqualTo(expected));
    }

    @SuppressWarnings("unchecked")
    private List<ScheduleItem> replacedItems() {
        ArgumentCaptor<List<ScheduleItem>> captor = ArgumentCaptor.forClass(List.class);
        verify(scheduleService).replaceDay(eq(TRIP_ID), eq(DAY_ID), captor.capture());
        return captor.getValue();
    }

    /** 장소마다 2시간 간격(09:00, 11:00, ...), 체류 60분. 요청에는 번호·시각·체류만 있다. */
    private static PlanApplyRequest request(long... nos) {
        List<PlanApplyItem> items = new java.util.ArrayList<>();
        for (int i = 0; i < nos.length; i++) {
            items.add(new PlanApplyItem(nos[i], LocalTime.of(9 + i * 2, 0), 60));
        }
        return new PlanApplyRequest(3L, items, null);
    }
}
