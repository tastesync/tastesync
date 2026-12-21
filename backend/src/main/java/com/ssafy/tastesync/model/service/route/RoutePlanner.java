package com.ssafy.tastesync.model.service.route;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import com.ssafy.tastesync.model.dto.enums.InterestTag;
import com.ssafy.tastesync.model.dto.response.ScheduleItem;
import com.ssafy.tastesync.model.service.route.TravelTimes.Leg;

import lombok.RequiredArgsConstructor;

/**
 * 하루 장소들의 이동 시간표를 만들고 방문 순서·시각을 정한다 (순서 기준은 {@link RouteOptimizer}).
 * <p>
 * 이동 시간은 {@link TravelTimes}(카카오 자동차 시간, 없으면 직선거리 추정)로, 일정 검진(TRAVEL_TOO_SHORT)과 같은 값이다.
 * 분 단위로 올려 쓰므로 이렇게 정한 시각은 검진을 통과한다. 6곳이면 30구간을 동시에 묻는다.
 */
@Component
@RequiredArgsConstructor
public class RoutePlanner {

    private final TravelTimes travelTimes;

    /**
     * @param items AI 순서의 항목. 첫 항목의 방문 시각을 하루 시작 시각으로 쓴다
     * @param tags  items 와 같은 순서의 관심 분야 태그
     * @return 새 순서와 시각의 항목. 항목이 1곳 이하이면 그대로
     */
    public List<ScheduleItem> plan(List<ScheduleItem> items, List<List<InterestTag>> tags) {
        if (items.size() < 2) {
            return items;
        }
        int dayStart = items.getFirst().visitTime().toSecondOfDay() / 60;
        return RouteOptimizer.optimize(items, tags, travelMinutes(items), dayStart);
    }

    /** 화면 표시용 구간 이동 시간 ({@link TravelTimes#fromPrevious}). */
    public List<Integer> travelMinutesFromPrevious(List<ScheduleItem> items) {
        return travelTimes.fromPrevious(items);
    }

    private int[][] travelMinutes(List<ScheduleItem> items) {
        int n = items.size();
        List<Leg> legs = new ArrayList<>();
        for (ScheduleItem from : items) {
            for (ScheduleItem to : items) {
                legs.add(new Leg(from, to));
            }
        }
        List<Double> minutes = travelTimes.minutes(legs);
        int[][] matrix = new int[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                matrix[i][j] = i == j ? 0 : (int) Math.ceil(minutes.get(i * n + j));
            }
        }
        return matrix;
    }
}
