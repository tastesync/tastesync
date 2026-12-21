package com.ssafy.tastesync.model.service.ai;

import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;

import com.ssafy.tastesync.model.service.ai.dto.AiItem;
import com.ssafy.tastesync.model.service.ai.dto.AiOption;
import com.ssafy.tastesync.model.service.ai.dto.AiPlanInput;
import com.ssafy.tastesync.model.service.ai.dto.AiPlanResult;
import com.ssafy.tastesync.model.service.ai.dto.Candidate;

/**
 * 정해진 응답을 돌려주는 AI (설계 그림 3-21, 테스트·시연 대비). AI 키가 비어 있으면 이것이 뜬다 (명세 F08).
 * <p>
 * preset 에는 제목·추천 이유·방문 시각·체류 시간의 틀만 둔다. 관광지 번호는 받은 후보 앞에서부터 채운다.
 * 번호를 고정하면 여행마다 달라지는 후보 30곳에 없어서 결과 확인에서 거절되기 때문이다 (5일차 안건 N3).
 * 분석 UC-16 시나리오처럼 대안 1은 첫 후보에서 가장 가까운 곳을 차례로 골라 간격을 넉넉히(2시간) 두어
 * 대개 통과하고, 대안 2는 남은 후보를 받은 순서대로 넣고 간격을 10분으로 좁혀 이동 시간 오류가 난다.
 * 입력에 지역(regions)이 있으면 대안 1은 첫 지역, 대안 2는 둘째 지역의 후보에서만 고른다 (결과 확인 규칙과 같다).
 */
@Component
@ConditionalOnExpression("'${ai.api-key:}' == ''")
public class FakeAiGateway implements AiGateway {

    private final AiPlanResult preset = new AiPlanResult(List.of(
            new AiOption("바다 산책 코스", "바다와 자연을 좋아하는 동행이 많아 해안과 산책 장소를 여유 있게 묶었어요.",
                    List.of(slot("09:00", 60), slot("12:00", 60), slot("15:00", 60), slot("18:00", 60),
                            slot("21:00", 60))),
            new AiOption("카페·문화 코스", "카페와 문화 공간을 짧은 간격으로 이어 하루에 많이 둘러보도록 했어요.",
                    List.of(slot("10:00", 60), slot("11:10", 60), slot("12:20", 60), slot("13:30", 60)))));

    @Override
    public AiPlanResult generate(AiPlanInput input) {
        List<Candidate> used = new ArrayList<>();
        List<AiOption> options = new ArrayList<>();
        boolean nearestFirst = true;
        for (int index = 0; index < preset.options().size(); index++) {
            AiOption option = preset.options().get(index);
            List<Candidate> pool = pool(input, index);
            List<Candidate> remaining = new ArrayList<>(pool);
            remaining.removeAll(used);
            List<AiItem> items = new ArrayList<>();
            Candidate previous = null;
            for (AiItem slot : option.items()) {
                if (remaining.isEmpty()) {
                    remaining.addAll(pool);
                    items.forEach(item -> remaining.removeIf(c -> c.attractionNo().equals(item.attractionNo())));
                }
                if (remaining.isEmpty()) {
                    break;
                }
                Candidate picked = nearestFirst && previous != null ? nearest(previous, remaining) : remaining.getFirst();
                remaining.remove(picked);
                used.add(picked);
                items.add(new AiItem(picked.attractionNo(), slot.visitTime(), slot.stayMinutes()));
                previous = picked;
            }
            options.add(new AiOption(option.title(), option.reason(), items));
            nearestFirst = false;
        }
        return new AiPlanResult(options);
    }

    /** 대안 index 가 고를 수 있는 후보. 지역이 있으면 그 순서의 지역 후보, 없으면 전체. */
    private static List<Candidate> pool(AiPlanInput input, int index) {
        if (input.regions() == null || input.regions().size() <= index) {
            return input.candidates();
        }
        String region = input.regions().get(index).name();
        return input.candidates().stream().filter(candidate -> region.equals(candidate.region())).toList();
    }

    /** 순서만 비교하므로 위경도 차이의 제곱합을 쓴다. 좌표가 없으면 가장 먼 것으로 본다. */
    private static Candidate nearest(Candidate from, List<Candidate> pool) {
        Candidate best = pool.getFirst();
        double bestDistance = Double.MAX_VALUE;
        for (Candidate candidate : pool) {
            double distance = distance(from, candidate);
            if (distance < bestDistance) {
                best = candidate;
                bestDistance = distance;
            }
        }
        return best;
    }

    private static double distance(Candidate a, Candidate b) {
        if (a.latitude() == null || a.longitude() == null || b.latitude() == null || b.longitude() == null) {
            return Double.MAX_VALUE;
        }
        double dLat = a.latitude().doubleValue() - b.latitude().doubleValue();
        double dLng = a.longitude().doubleValue() - b.longitude().doubleValue();
        return dLat * dLat + dLng * dLng;
    }

    private static AiItem slot(String visitTime, int stayMinutes) {
        return new AiItem(null, visitTime, stayMinutes);
    }
}
