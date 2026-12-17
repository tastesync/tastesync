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
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.config.AiProperties;
import com.ssafy.tastesync.model.dao.TripDao;
import com.ssafy.tastesync.model.dto.Trip;
import com.ssafy.tastesync.model.dto.enums.InterestTag;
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
import com.ssafy.tastesync.model.service.validation.ValidationService;

import lombok.RequiredArgsConstructor;

/**
 * AI 대안 생성 순서를 조정한다 (설계 그림 3-21·교류도 4-18, 명세 F08 1~7번).
 * AI 를 트랜잭션 밖에서 호출하므로 @Transactional 을 붙이지 않는다 (설계 3.12). 결과는 저장하지 않는다.
 * <ol>
 *   <li>방장(A004)과 일차(T002)를 검사하고 여행의 시도 코드·version 을 읽는다 (TripDao.findById 읽기만)</li>
 *   <li>회원별 하루 한도 (I005)</li>
 *   <li>후보 선정 (I006)</li>
 *   <li>AI 호출과 결과 확인. 형식 오류(I002)만 retryLimit 번 다시 요청한다. I003·I001 은 그대로 던진다</li>
 *   <li>장소명·주소·좌표·비용을 DB 값으로 채우고, 대안마다 검진한다</li>
 * </ol>
 */
@Service
@RequiredArgsConstructor
public class BasicAiPlanService implements AiPlanService {

    private static final Pattern HH_MM = Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d$");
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

    @Override
    public AiPlanResponse create(Long mno, Long tripId, Long dayId) {
        tripAccessService.requireOwner(tripId, mno);
        tripAccessService.requireDay(tripId, dayId);
        Trip trip = tripDao.findById(tripId);

        aiCallLimiter.acquire(mno);
        CandidateSet candidateSet = candidateSelector.select(trip);
        AiPlanResult result = generateWithRetry(AiPlanInput.from(candidateSet));

        Map<Long, Candidate> candidates = candidateSet.candidates().stream()
                .collect(Collectors.toMap(Candidate::attractionNo, Function.identity()));
        List<PlanOption> plans = result.options().stream()
                .map(option -> toPlan(option, fillItems(option, candidates), candidates))
                .toList();
        return new AiPlanResponse(trip.getVersion(), plans);
    }

    /** AI 를 부르고 결과를 확인한다. 형식 오류(I002)면 retryLimit 번만 다시 요청하고, 또 틀리면 I002. */
    private AiPlanResult generateWithRetry(AiPlanInput request) {
        Set<Long> candidateNos = request.candidates().stream().map(Candidate::attractionNo).collect(Collectors.toSet());
        BusinessException formatError = null;
        for (int attempt = 0; attempt <= properties.retryLimit(); attempt++) {
            try {
                AiPlanResult result = aiGateway.generate(request);
                verifyResult(result, candidateNos);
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
     * 명세 F08 4번: 후보에 없는 관광지 번호, 한 대안 안의 중복 장소, 잘못된 시각 형식을 거절한다.
     * 대안 수 2개(안건 N8), 장소 4~6곳, 체류 시간 없음(안건 N5)도 형식 오류로 본다.
     */
    private void verifyResult(AiPlanResult result, Set<Long> candidates) {
        if (result == null || result.options() == null || result.options().size() != OPTION_COUNT) {
            throw new BusinessException(ResCode.I002);
        }
        for (AiOption option : result.options()) {
            List<AiItem> items = option == null ? null : option.items();
            if (items == null || items.size() < MIN_ITEMS || items.size() > MAX_ITEMS) {
                throw new BusinessException(ResCode.I002);
            }
            Set<Long> seen = new HashSet<>();
            for (AiItem item : items) {
                boolean valid = item != null
                        && candidates.contains(item.attractionNo())
                        && seen.add(item.attractionNo())
                        && item.visitTime() != null && HH_MM.matcher(item.visitTime()).matches()
                        && item.stayMinutes() != null && item.stayMinutes() > 0;
                if (!valid) {
                    throw new BusinessException(ResCode.I002);
                }
            }
        }
    }

    /**
     * 대안 항목을 ScheduleItem 으로 만든다. itemId 는 null, sortOrder 는 1부터.
     * 장소명·좌표·비용은 후보(DB 값), 주소는 후보에 없어 AttractionService.getReference 로 채운다 (명세 F08 5번, 안건 N2).
     * 방문 시각과 체류 시간은 AI 값이다.
     */
    private List<ScheduleItem> fillItems(AiOption option, Map<Long, Candidate> candidates) {
        List<ScheduleItem> items = new ArrayList<>();
        int sortOrder = 1;
        for (AiItem item : option.items()) {
            Candidate candidate = candidates.get(item.attractionNo());
            AttractionReference reference = attractionService.getReference(item.attractionNo());
            items.add(new ScheduleItem(null, sortOrder++, candidate.attractionNo(), candidate.title(),
                    reference.address(), candidate.latitude(), candidate.longitude(),
                    LocalTime.parse(item.visitTime()), item.stayMinutes(), candidate.cost()));
        }
        return items;
    }

    /**
     * 비용이 있는 항목만 더하고, 없는 항목이 있으면 hasUnknownCost (A 의 DayResponseAssembler 와 같은 규칙).
     * 항목 태그는 후보 값으로 채운다 (6일차 안건 P7. 추가 조회 없음).
     */
    private PlanOption toPlan(AiOption option, List<ScheduleItem> items, Map<Long, Candidate> candidates) {
        int totalCost = items.stream().map(ScheduleItem::cost).filter(Objects::nonNull).mapToInt(Integer::intValue).sum();
        boolean hasUnknownCost = items.stream().anyMatch(item -> item.cost() == null);
        Map<Long, List<InterestTag>> itemTags = new LinkedHashMap<>();
        for (ScheduleItem item : items) {
            itemTags.put(item.attractionNo(), candidates.get(item.attractionNo()).interestTags());
        }
        return new PlanOption(option.title(), option.reason(), items, totalCost, hasUnknownCost,
                validationService.validateDay(items), itemTags);
    }
}
