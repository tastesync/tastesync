package com.ssafy.tastesync.model.service;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.config.AiProperties;
import com.ssafy.tastesync.model.dao.TripDao;
import com.ssafy.tastesync.model.dto.Trip;
import com.ssafy.tastesync.model.dto.enums.InterestTag;
import com.ssafy.tastesync.model.dto.request.AiPlanStart;
import com.ssafy.tastesync.model.dto.response.AiPlanResponse;
import com.ssafy.tastesync.model.dto.response.AttractionReference;
import com.ssafy.tastesync.model.dto.response.PlanOption;
import com.ssafy.tastesync.model.dto.response.ScheduleItem;
import com.ssafy.tastesync.model.service.ai.AiCallLimiter;
import com.ssafy.tastesync.model.service.ai.AiGateway;
import com.ssafy.tastesync.model.service.ai.CandidateSelector;
import com.ssafy.tastesync.model.service.ai.dto.AiItem;
import com.ssafy.tastesync.model.service.ai.dto.AiOption;
import com.ssafy.tastesync.model.service.ai.dto.AiPlanInput;
import com.ssafy.tastesync.model.service.ai.dto.AiPlanResult;
import com.ssafy.tastesync.model.service.ai.dto.Candidate;
import com.ssafy.tastesync.model.service.ai.dto.CandidateSet;
import com.ssafy.tastesync.model.service.ai.dto.StartPoint;
import com.ssafy.tastesync.model.service.route.RoutePlanner;
import com.ssafy.tastesync.model.service.validation.ValidationService;

import lombok.RequiredArgsConstructor;

/**
 * AI 대안 생성 순서를 조정한다 (설계 그림 3-21·교류도 4-18, 명세 F08 1~7번).
 * AI 를 트랜잭션 밖에서 호출하므로 @Transactional 을 붙이지 않는다 (설계 3.12). 결과는 저장하지 않는다.
 * <ol>
 *   <li>방장(A004)과 일차(T002)를 검사하고 여행의 시도 코드·version 을 읽는다 (TripDao.findById 읽기만)</li>
 *   <li>회원별 하루 한도 (I005)</li>
 *   <li>후보 선정 (I006). 출발지가 있으면 그 반경 안에서, 없으면 서버가 정한 지역 두 곳(A, B)에서 고른다
 *       (CandidateSelector)</li>
 *   <li>AI 호출과 결과 확인. 대안마다 한 지역의 후보만 썼는지도 본다. 형식 오류(I002)만 retryLimit 번 다시 요청한다.
 *       I003·I001 은 그대로 던진다</li>
 *   <li>장소명·주소·좌표·비용을 DB 값으로 채우고, 방문 순서·시각을 자동차 이동 시간으로 다시 정한 뒤, 대안마다 검진한다</li>
 * </ol>
 * AI 는 장소만 고르고, 순서와 시각은 서버가 정한다 (RoutePlanner, 하루 시작 09:00). AI 에 시각 계산을 맡기면
 * 추론이 길어져 30초 제한(I003)을 자주 넘기고, 좌표로 이동 시간을 정확히 계산하지 못해 동선도 어긋난다.
 */
@Service
@RequiredArgsConstructor
public class BasicAiPlanService implements AiPlanService {

    private static final LocalTime DAY_START = LocalTime.of(9, 0);
    private static final int OPTION_COUNT = 2;
    private static final int MIN_ITEMS = 4;
    private static final int MAX_ITEMS = 6;

    private final TripDao tripDao;
    private final TripAccessService tripAccessService;
    private final AiCallLimiter aiCallLimiter;
    private final CandidateSelector candidateSelector;
    private final AiGateway aiGateway;
    private final ValidationService validationService;
    private final AttractionService attractionService;
    private final AiProperties properties;
    private final RoutePlanner routePlanner;

    @Override
    public AiPlanResponse create(Long mno, Long tripId, Long dayId, AiPlanStart start) {
        tripAccessService.requireOwner(tripId, mno);
        tripAccessService.requireDay(tripId, dayId);
        Trip trip = tripDao.findById(tripId);

        aiCallLimiter.acquire(mno);
        StartPoint startPoint = start == null ? null : new StartPoint(start.name(), start.latitude(), start.longitude());
        CandidateSet candidateSet = candidateSelector.select(trip, dayId, startPoint);
        // 출발지 근처에서 고르지 못했으면 출발지는 쓰지 않는다 (제주 밖 출발지에서 이동 시간을 재지 않게)
        ScheduleItem origin = candidateSet.startApplied() ? origin(start) : null;
        Map<Long, Candidate> candidates = candidateSet.candidates().stream()
                .collect(Collectors.toMap(Candidate::attractionNo, Function.identity()));
        AiPlanInput input = new AiPlanInput(candidateSet.candidates(), candidateSet.preferences(), candidateSet.regions(),
                origin == null ? null : start.name());
        AiPlanResult result = generateWithRetry(input, candidates);

        List<PlanOption> plans = result.options().stream()
                .map(option -> toPlan(option, fillItems(option, candidates, origin), candidates, origin))
                .toList();
        return new AiPlanResponse(trip.getVersion(), plans, candidateSet.startApplied());
    }

    /** 이동 시간 계산용 출발지. 좌표만 쓰고 sortOrder 는 0 이다. */
    private static ScheduleItem origin(AiPlanStart start) {
        return new ScheduleItem(null, 0, null, start.name(), null, start.latitude(), start.longitude(),
                null, null, null);
    }

    /** AI 를 부르고 결과를 확인한다. 형식 오류(I002)면 retryLimit 번만 다시 요청하고, 또 틀리면 I002. */
    private AiPlanResult generateWithRetry(AiPlanInput request, Map<Long, Candidate> candidates) {
        boolean regional = !request.regions().isEmpty();
        BusinessException formatError = null;
        for (int attempt = 0; attempt <= properties.retryLimit(); attempt++) {
            try {
                AiPlanResult result = aiGateway.generate(request);
                verifyResult(result, candidates, regional);
                return result;
            } catch (BusinessException e) {
                if (e.getResCode() != ResCode.I002) {
                    throw e;
                }
                formatError = e;
            }
        }
        throw formatError;
    }

    /**
     * 명세 F08 4번: 후보에 없는 관광지 번호, 한 대안 안의 중복 장소를 거절한다.
     * 방문 시각은 서버가 정하므로 AI 의 visitTime 은 검사하지 않는다 (없어도 된다).
     * 대안 수 2개(안건 N8), 장소 4~6곳, 체류 시간 없음(안건 N5)도 형식 오류로 본다.
     * 지역을 나눴으면(regional) 대안마다 한 지역의 후보만 써야 하고 두 대안의 지역이 달라야 한다.
     * 대안 순서가 A·B 반대여도 받는다.
     */
    private void verifyResult(AiPlanResult result, Map<Long, Candidate> candidates, boolean regional) {
        if (result == null || result.options() == null || result.options().size() != OPTION_COUNT) {
            throw new BusinessException(ResCode.I002);
        }
        Set<String> usedRegions = new HashSet<>();
        for (AiOption option : result.options()) {
            List<AiItem> items = option == null ? null : option.items();
            if (items == null || items.size() < MIN_ITEMS || items.size() > MAX_ITEMS) {
                throw new BusinessException(ResCode.I002);
            }
            Set<Long> seen = new HashSet<>();
            for (AiItem item : items) {
                boolean valid = item != null
                        && candidates.containsKey(item.attractionNo())
                        && seen.add(item.attractionNo())
                        && item.stayMinutes() != null && item.stayMinutes() > 0;
                if (!valid) {
                    throw new BusinessException(ResCode.I002);
                }
            }
            if (regional) {
                Set<String> regions = items.stream()
                        .map(item -> candidates.get(item.attractionNo()).region())
                        .collect(Collectors.toSet());
                if (regions.size() != 1 || regions.contains(null) || !usedRegions.addAll(regions)) {
                    throw new BusinessException(ResCode.I002);
                }
            }
        }
    }

    /**
     * 대안 항목을 ScheduleItem 으로 만든다. itemId 는 null.
     * 장소명·좌표·비용은 후보(DB 값), 주소는 후보에 없어 AttractionService.getReference 로 채운다 (명세 F08 5번, 안건 N2).
     * 장소와 체류 시간은 AI 값이다. 방문 순서와 시각은 RoutePlanner 가 자동차 이동 시간으로 다시 정한다
     * (시간대 배치 → 출발·도착점 → 총 이동 시간 순. 하루 시작은 09:00). AI 가 준 visitTime 은 쓰지 않는다.
     * 출발지가 있으면 첫 장소는 09:00 + 출발지에서 오는 시간에 시작한다.
     */
    private List<ScheduleItem> fillItems(AiOption option, Map<Long, Candidate> candidates, ScheduleItem origin) {
        List<ScheduleItem> items = new ArrayList<>();
        List<List<InterestTag>> tags = new ArrayList<>();
        int sortOrder = 1;
        for (AiItem item : option.items()) {
            Candidate candidate = candidates.get(item.attractionNo());
            AttractionReference reference = attractionService.getReference(item.attractionNo());
            items.add(new ScheduleItem(null, sortOrder++, candidate.attractionNo(), candidate.title(),
                    reference.address(), candidate.latitude(), candidate.longitude(),
                    DAY_START, item.stayMinutes(), candidate.cost()));
            tags.add(candidate.interestTags());
        }
        return routePlanner.plan(items, tags, origin);
    }

    /**
     * 비용이 있는 항목만 더하고, 없는 항목이 있으면 hasUnknownCost (A 의 DayResponseAssembler 와 같은 규칙).
     * 항목 태그는 후보 값으로 채운다 (6일차 안건 P7. 추가 조회 없음).
     */
    private PlanOption toPlan(AiOption option, List<ScheduleItem> items, Map<Long, Candidate> candidates,
                              ScheduleItem origin) {
        int totalCost = items.stream().map(ScheduleItem::cost).filter(Objects::nonNull).mapToInt(Integer::intValue).sum();
        boolean hasUnknownCost = items.stream().anyMatch(item -> item.cost() == null);
        Map<Long, List<InterestTag>> itemTags = new LinkedHashMap<>();
        for (ScheduleItem item : items) {
            itemTags.put(item.attractionNo(), candidates.get(item.attractionNo()).interestTags());
        }
        return new PlanOption(option.title(), option.reason(), items, totalCost, hasUnknownCost,
                validationService.validateDay(items), itemTags,
                routePlanner.travelMinutesFromPrevious(items, origin));
    }
}
