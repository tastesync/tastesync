package com.ssafy.tastesync.model.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.config.AiProperties;
import com.ssafy.tastesync.config.ValidationProperties;
import com.ssafy.tastesync.model.dao.TripDao;
import com.ssafy.tastesync.model.dto.Trip;
import com.ssafy.tastesync.model.dto.enums.InterestTag;
import com.ssafy.tastesync.model.dto.enums.ValidationStatus;
import com.ssafy.tastesync.model.dto.request.AiPlanStart;
import com.ssafy.tastesync.model.dto.response.AiPlanResponse;
import com.ssafy.tastesync.model.dto.response.AttractionReference;
import com.ssafy.tastesync.model.dto.response.PlanOption;
import com.ssafy.tastesync.model.dto.response.ScheduleItem;
import com.ssafy.tastesync.model.dto.response.ValidationResult;
import com.ssafy.tastesync.model.service.ai.AiCallLimiter;
import com.ssafy.tastesync.model.service.ai.AiGateway;
import com.ssafy.tastesync.model.service.ai.CandidateSelector;
import com.ssafy.tastesync.model.service.ai.dto.AiItem;
import com.ssafy.tastesync.model.service.ai.dto.AiOption;
import com.ssafy.tastesync.model.service.ai.dto.AiPlanResult;
import com.ssafy.tastesync.model.service.ai.dto.AnonymousPreference;
import com.ssafy.tastesync.model.service.ai.dto.Candidate;
import com.ssafy.tastesync.model.service.ai.dto.CandidateSet;
import com.ssafy.tastesync.model.service.ai.dto.Region;
import com.ssafy.tastesync.model.service.ai.dto.StartPoint;
import com.ssafy.tastesync.model.service.route.FakeRouteGateway;
import com.ssafy.tastesync.model.service.route.RoutePlanner;
import com.ssafy.tastesync.model.service.route.TravelTimes;
import com.ssafy.tastesync.model.service.validation.TravelTimeRule;
import com.ssafy.tastesync.model.service.validation.ValidationService;

/**
 * 교류도 4-18 순서와 명세 F08 의 오류·재요청 규칙. 후보는 101~110 (비용: 110 만 null).
 */
class BasicAiPlanServiceTest {

    private static final TravelTimes TRAVEL_TIMES = new TravelTimes(new FakeRouteGateway(), new ValidationProperties(30, 12));

    private static final Long MNO = 1L;
    private static final Long TRIP_ID = 10L;
    private static final Long DAY_ID = 100L;
    private static final ValidationResult PASS = new ValidationResult(ValidationStatus.PASS, List.of());

    private final TripDao tripDao = mock(TripDao.class);
    private final TripAccessService tripAccessService = mock(TripAccessService.class);
    private final AiCallLimiter aiCallLimiter = mock(AiCallLimiter.class);
    private final CandidateSelector candidateSelector = mock(CandidateSelector.class);
    private final AiGateway aiGateway = mock(AiGateway.class);
    private final ValidationService validationService = mock(ValidationService.class);
    private final AttractionService attractionService = mock(AttractionService.class);
    private final BasicAiPlanService service = new BasicAiPlanService(tripDao, tripAccessService, aiCallLimiter,
            candidateSelector, aiGateway, validationService, attractionService,
            new AiProperties(20, 30, 1, 30, 5, null, null, null, 0, 0), new RoutePlanner(TRAVEL_TIMES));

    private final List<Candidate> candidates = new ArrayList<>();

    @BeforeEach
    void setUp() {
        Trip trip = new Trip();
        trip.setTripId(TRIP_ID);
        trip.setSidoCode(39);
        trip.setVersion(7L);
        given(tripDao.findById(TRIP_ID)).willReturn(trip);
        for (long no = 101; no <= 110; no++) {
            candidates.add(new Candidate(no, "장소" + no, List.of(InterestTag.SEA), 60, no == 110 ? null : 5000,
                    new BigDecimal("33.4"), new BigDecimal("126.5")));
        }
        given(candidateSelector.select(eq(trip), eq(DAY_ID), any())).willReturn(new CandidateSet(candidates,
                List.of(new AnonymousPreference(List.of(InterestTag.SEA)))));
        given(attractionService.getReference(anyLong())).willAnswer(call -> {
            Long no = call.getArgument(0);
            return new AttractionReference(no, "DB" + no, "제주 주소 " + no, null, null, 60, 5000);
        });
        given(validationService.validateDay(any())).willReturn(PASS);
    }

    @Test
    void create_success_fillsDbValuesAndValidatesEachOption() {
        given(aiGateway.generate(any())).willReturn(result(option(101, 102, 103, 104), option(105, 106, 107, 108, 110)));

        AiPlanResponse response = service.create(MNO, TRIP_ID, DAY_ID);

        assertThat(response.baseVersion()).isEqualTo(7L);
        assertThat(response.plans()).hasSize(2);
        PlanOption first = response.plans().getFirst();
        ScheduleItem item = first.items().getFirst();
        assertThat(item.itemId()).isNull();
        assertThat(first.items()).extracting(ScheduleItem::sortOrder).containsExactly(1, 2, 3, 4);
        assertThat(item.placeName()).isEqualTo("장소101");
        assertThat(item.address()).isEqualTo("제주 주소 101");
        assertThat(item.latitude()).isEqualByComparingTo("33.4");
        assertThat(item.visitTime()).isEqualTo(LocalTime.of(10, 30));
        assertThat(item.stayMinutes()).isEqualTo(60);
        assertThat(first.totalCost()).isEqualTo(20000);
        assertThat(first.hasUnknownCost()).isFalse();
        assertThat(response.plans().get(1).totalCost()).isEqualTo(20000);
        assertThat(response.plans().get(1).hasUnknownCost()).isTrue();
        assertThat(first.validation()).isEqualTo(PASS);
        assertThat(first.itemTags()).containsOnlyKeys(101L, 102L, 103L, 104L);
        assertThat(first.itemTags().get(101L)).containsExactly(InterestTag.SEA);
        assertThat(response.plans().get(1).itemTags().keySet()).containsExactly(105L, 106L, 107L, 108L, 110L);
        // 화면 표시용 구간 이동 시간: items 와 같은 길이, 첫 항목은 null
        assertThat(first.travelMinutes()).hasSize(4);
        assertThat(first.travelMinutes().getFirst()).isNull();
        assertThat(first.travelMinutes().subList(1, 4)).doesNotContainNull();
        verify(validationService, times(2)).validateDay(any());
        verify(aiCallLimiter).acquire(MNO);
    }

    @Test
    void create_notOwner_A004_nothingElseCalled() {
        willThrow(new BusinessException(ResCode.A004)).given(tripAccessService).requireOwner(TRIP_ID, MNO);

        assertResCode(ResCode.A004);
        verifyNoInteractions(aiCallLimiter, candidateSelector, aiGateway);
    }

    @Test
    void create_dayOfOtherTrip_T002() {
        willThrow(new BusinessException(ResCode.T002)).given(tripAccessService).requireDay(TRIP_ID, DAY_ID);

        assertResCode(ResCode.T002);
        verifyNoInteractions(aiCallLimiter, aiGateway);
    }

    @Test
    void create_overDailyLimit_I005_noSelectionNoAi() {
        willThrow(new BusinessException(ResCode.I005)).given(aiCallLimiter).acquire(MNO);

        assertResCode(ResCode.I005);
        verifyNoInteractions(candidateSelector, aiGateway);
    }

    @Test
    void create_tooFewCandidates_I006_noAi() {
        given(candidateSelector.select(any(), any(), any())).willThrow(new BusinessException(ResCode.I006));

        assertResCode(ResCode.I006);
        verifyNoInteractions(aiGateway);
    }

    @Test
    void create_formatErrorOnce_retriesAndCountsLimitOnce() {
        given(aiGateway.generate(any()))
                .willReturn(result(option(101, 102, 103, 999), option(105, 106, 107, 108)))
                .willReturn(result(option(101, 102, 103, 104), option(105, 106, 107, 108)));

        assertThat(service.create(MNO, TRIP_ID, DAY_ID).plans()).hasSize(2);
        verify(aiGateway, times(2)).generate(any());
        verify(aiCallLimiter, times(1)).acquire(MNO);
    }

    @Test
    void create_formatErrorTwice_I002_calledTwice() {
        given(aiGateway.generate(any())).willThrow(new BusinessException(ResCode.I002));

        assertResCode(ResCode.I002);
        verify(aiGateway, times(2)).generate(any());
    }

    @Test
    void create_invalidResults_I002() {
        List<AiPlanResult> invalid = List.of(
                result(option(101, 102, 103, 999), option(105, 106, 107, 108)),          // 후보 밖 번호
                result(option(101, 102, 103, 101), option(105, 106, 107, 108)),          // 중복 장소
                result(new AiOption("t", "r", List.of(item(101, "09:00", null), item(102, "10:00", 60),
                        item(103, "11:00", 60), item(104, "12:00", 60))), option(105, 106, 107, 108)), // 체류 없음
                result(option(101, 102, 103), option(105, 106, 107, 108)),                // 3곳
                result(option(101, 102, 103, 104, 105, 106, 107), option(108, 109, 110, 101)), // 7곳
                result(option(101, 102, 103, 104)));                                     // 대안 1개
        for (AiPlanResult bad : invalid) {
            given(aiGateway.generate(any())).willReturn(bad);
            assertResCode(ResCode.I002);
        }
    }

    @Test
    void create_aiVisitTimeIgnored_dayStartsAtTenThirty() {
        // 방문 시각은 서버가 정하므로 AI 가 시각을 안 주거나 엉뚱하게 줘도 형식 오류가 아니다
        given(aiGateway.generate(any())).willReturn(result(
                new AiOption("t", "r", List.of(item(101, null, 60), item(102, "9:7", 60),
                        item(103, "25:00", 60), item(104, "13:00", 60))),
                option(105, 106, 107, 108)));

        List<ScheduleItem> items = service.create(MNO, TRIP_ID, DAY_ID).plans().getFirst().items();

        assertThat(items.getFirst().visitTime()).isEqualTo(LocalTime.of(10, 30));
        assertThat(items).extracting(ScheduleItem::attractionNo).containsExactlyInAnyOrder(101L, 102L, 103L, 104L);
    }

    @Test
    void create_timeoutOrProviderError_notRetried() {
        for (ResCode code : List.of(ResCode.I003, ResCode.I001)) {
            AiGateway failing = mock(AiGateway.class);
            given(failing.generate(any())).willThrow(new BusinessException(code));
            BasicAiPlanService failingService = new BasicAiPlanService(tripDao, tripAccessService, aiCallLimiter,
                    candidateSelector, failing, validationService, attractionService,
                    new AiProperties(20, 30, 1, 30, 5, null, null, null, 0, 0), new RoutePlanner(TRAVEL_TIMES));

            assertThatThrownBy(() -> failingService.create(MNO, TRIP_ID, DAY_ID))
                    .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getResCode()).isEqualTo(code));
            verify(failing, times(1)).generate(any());
        }
        verify(validationService, never()).validateDay(any());
    }

    @Test
    void create_gapShorterThanTravel_delaysVisitTimeToPassValidation() {
        // 201 → 202 는 약 20km (30km/h 로 약 40분). AI 는 10분만 두었다.
        givenCandidates(
                candidate(201, "33.5000", "126.5000"), candidate(202, "33.5000", "126.7158"),
                candidate(203, "33.5000", "126.7160"), candidate(204, "33.5000", "126.5000"));
        given(aiGateway.generate(any())).willReturn(result(
                new AiOption("t", "r", List.of(item(201, "09:00", 60), item(202, "10:10", 60),
                        item(203, "11:20", 60), item(204, "12:30", 60))),
                option(201, 202, 203, 204)));

        List<ScheduleItem> items = service.create(MNO, TRIP_ID, DAY_ID).plans().getFirst().items();

        // 순서와 시각은 서버가 정한다. 하루는 10:30 에 시작한다
        assertThat(items.get(0).visitTime()).isEqualTo(LocalTime.of(10, 30));
        assertThat(items).allSatisfy(item -> assertThat(item.visitTime().getMinute() % 5).isZero());
        // 검진과 같은 계산이므로 이동 시간 오류가 남지 않는다
        assertThat(new TravelTimeRule(TRAVEL_TIMES).check(items)).isEmpty();
        assertThat(new TravelTimeRule(TRAVEL_TIMES)
                .check(service.create(MNO, TRIP_ID, DAY_ID).plans().get(1).items())).isEmpty();
    }

    @Test
    void create_nightViewPlace_movedToEndAfterSix() {
        // AI 는 야경 장소(202)를 두 번째에 두었다
        givenCandidates(
                candidate(201, "33.5000", "126.5000", InterestTag.SEA),
                candidate(202, "33.5000", "126.5100", InterestTag.NIGHT_VIEW),
                candidate(203, "33.5000", "126.5200", InterestTag.NATURE),
                candidate(204, "33.5000", "126.5300", InterestTag.HISTORY));
        given(aiGateway.generate(any())).willReturn(result(option(201, 202, 203, 204), option(201, 202, 203, 204)));

        List<ScheduleItem> items = service.create(MNO, TRIP_ID, DAY_ID).plans().getFirst().items();

        assertThat(items.getLast().attractionNo()).isEqualTo(202L);
        assertThat(items.getLast().visitTime()).isAfterOrEqualTo(LocalTime.of(18, 0));
        assertThat(items).extracting(ScheduleItem::sortOrder).containsExactly(1, 2, 3, 4);
    }

    @Test
    void create_overlapWithoutCoordinates_startsAfterPreviousEnds() {
        givenCandidates(candidate(201, null, null), candidate(202, null, null), candidate(203, null, null),
                candidate(204, null, null));
        given(aiGateway.generate(any())).willReturn(result(
                new AiOption("t", "r", List.of(item(201, "09:00", 90), item(202, "10:00", 60),
                        item(203, "11:30", 60), item(204, "12:31", 60))),
                option(201, 202, 203, 204)));

        List<ScheduleItem> items = service.create(MNO, TRIP_ID, DAY_ID).plans().getFirst().items();

        // 좌표가 없으면 이동 시간 0 으로 보고, 앞 장소가 끝나는 시각에 이어 붙인다 (순서는 그대로)
        assertThat(items).extracting(ScheduleItem::attractionNo).containsExactly(201L, 202L, 203L, 204L);
        assertThat(items).extracting(ScheduleItem::visitTime).containsExactly(
                LocalTime.of(10, 30), LocalTime.of(12, 0), LocalTime.of(13, 0), LocalTime.of(14, 0));
    }

    @Test
    void create_regions_eachOptionFromOneRegion_ok() {
        givenRegionalCandidates();
        // 대안 순서가 B, A 로 와도 받는다
        given(aiGateway.generate(any())).willReturn(result(option(105, 106, 107, 108), option(101, 102, 103, 104)));

        AiPlanResponse response = service.create(MNO, TRIP_ID, DAY_ID);

        assertThat(response.plans()).hasSize(2);
        verify(aiGateway, times(1)).generate(any());
    }

    @Test
    void create_regions_optionMixesRegions_retriesThenI002() {
        givenRegionalCandidates();
        given(aiGateway.generate(any())).willReturn(result(option(101, 102, 103, 105), option(106, 107, 108, 104)));

        assertResCode(ResCode.I002);
        verify(aiGateway, times(2)).generate(any());
    }

    @Test
    void create_regions_bothOptionsSameRegion_I002() {
        givenRegionalCandidates();
        given(aiGateway.generate(any())).willReturn(result(option(101, 102, 103, 104), option(104, 103, 102, 101)));

        assertResCode(ResCode.I002);
    }

    @Test
    void create_regions_passedToAi() {
        givenRegionalCandidates();
        given(aiGateway.generate(any())).willReturn(result(option(101, 102, 103, 104), option(105, 106, 107, 108)));

        service.create(MNO, TRIP_ID, DAY_ID);

        verify(aiGateway).generate(argThat(input -> input.regions().equals(
                List.of(new Region("A", 4), new Region("B", 4)))
                && input.candidates().stream().allMatch(c -> c.region() != null)));
    }

    /** 101~104 는 지역 A, 105~108 은 지역 B. */
    private void givenRegionalCandidates() {
        List<Candidate> regional = new ArrayList<>();
        for (long no = 101; no <= 108; no++) {
            regional.add(candidate(no, "33.4", "126.5").withRegion(no <= 104 ? "A" : "B"));
        }
        given(candidateSelector.select(any(), any(), any())).willReturn(new CandidateSet(regional,
                List.of(new AnonymousPreference(List.of(InterestTag.SEA))),
                List.of(new Region("A", 4), new Region("B", 4))));
    }

    // 후보는 모두 (33.4, 126.5). 출발지는 위도 0.05도 북쪽(약 5.6km, 30km/h 로 12분)
    private static final AiPlanStart START = new AiPlanStart("애월 숙소", new BigDecimal("33.45"), new BigDecimal("126.5"));

    @Test
    void create_startApplied_firstPlaceAfterTravelFromStart() {
        givenStartApplied(true);
        given(aiGateway.generate(any())).willReturn(result(option(101, 102, 103, 104), option(105, 106, 107, 108)));

        AiPlanResponse response = service.create(MNO, TRIP_ID, DAY_ID, START);

        assertThat(response.startApplied()).isTrue();
        PlanOption first = response.plans().getFirst();
        assertThat(first.travelMinutes().getFirst()).isEqualTo(12);
        // 10:30 + 12분을 5분 단위로 올린 시각
        assertThat(first.items().getFirst().visitTime()).isEqualTo(LocalTime.of(10, 45));
        verify(candidateSelector).select(any(), eq(DAY_ID), eq(new StartPoint("애월 숙소", new BigDecimal("33.45"),
                new BigDecimal("126.5"))));
        verify(aiGateway).generate(argThat(input -> "애월 숙소".equals(input.startName())));
    }

    @Test
    void create_startNotApplied_ignoresStart() {
        // 출발지 근처에 장소가 모자라 출발지 없이 고른 경우: 이동 시간·이름 모두 쓰지 않는다
        givenStartApplied(false);
        given(aiGateway.generate(any())).willReturn(result(option(101, 102, 103, 104), option(105, 106, 107, 108)));

        AiPlanResponse response = service.create(MNO, TRIP_ID, DAY_ID, START);

        assertThat(response.startApplied()).isFalse();
        assertThat(response.plans().getFirst().travelMinutes().getFirst()).isNull();
        assertThat(response.plans().getFirst().items().getFirst().visitTime()).isEqualTo(LocalTime.of(10, 30));
        verify(aiGateway).generate(argThat(input -> input.startName() == null));
    }

    @Test
    void create_noStart_selectsWithoutStart() {
        given(aiGateway.generate(any())).willReturn(result(option(101, 102, 103, 104), option(105, 106, 107, 108)));

        AiPlanResponse response = service.create(MNO, TRIP_ID, DAY_ID);

        assertThat(response.startApplied()).isFalse();
        verify(candidateSelector).select(any(), eq(DAY_ID), isNull());
    }

    private void givenStartApplied(boolean applied) {
        given(candidateSelector.select(any(), any(), any())).willReturn(new CandidateSet(candidates,
                List.of(new AnonymousPreference(List.of(InterestTag.SEA))), List.of(), applied));
    }

    @Test
    void basicAiPlanService_hasNoTransactional() {
        assertThat(BasicAiPlanService.class.isAnnotationPresent(Transactional.class)).isFalse();
        assertThat(List.of(BasicAiPlanService.class.getDeclaredMethods()))
                .noneMatch(m -> m.isAnnotationPresent(Transactional.class));
    }

    private void assertResCode(ResCode expected) {
        assertThatThrownBy(() -> service.create(MNO, TRIP_ID, DAY_ID))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getResCode()).isEqualTo(expected));
    }

    private void givenCandidates(Candidate... list) {
        given(candidateSelector.select(any(), any(), any())).willReturn(new CandidateSet(List.of(list),
                List.of(new AnonymousPreference(List.of(InterestTag.SEA)))));
    }

    /** 체류 60분, 비용 5,000원, 태그 SEA. 좌표가 null 이면 좌표 없음. */
    private static Candidate candidate(long no, String latitude, String longitude) {
        return candidate(no, latitude, longitude, InterestTag.SEA);
    }

    private static Candidate candidate(long no, String latitude, String longitude, InterestTag tag) {
        return new Candidate(no, "장소" + no, List.of(tag), 60, 5000,
                latitude == null ? null : new BigDecimal(latitude), longitude == null ? null : new BigDecimal(longitude));
    }

    private static AiPlanResult result(AiOption... options) {
        return new AiPlanResult(List.of(options));
    }

    /** 장소 번호마다 2시간 간격 (09:00, 11:00, ...), 체류 60분. */
    private static AiOption option(long... nos) {
        List<AiItem> items = new ArrayList<>();
        for (int i = 0; i < nos.length; i++) {
            items.add(item(nos[i], String.format("%02d:00", 9 + i * 2), 60));
        }
        return new AiOption("제목", "이유", items);
    }

    private static AiItem item(long no, String visitTime, Integer stayMinutes) {
        return new AiItem(no, visitTime, stayMinutes);
    }
}
