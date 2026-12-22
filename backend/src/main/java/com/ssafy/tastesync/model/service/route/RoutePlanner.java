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
        return plan(items, tags, null);
    }

    /**
     * @param origin 출발지. 좌표만 쓴다 (나머지 값은 비워도 된다). null 이면 첫 장소에서 하루를 시작한다
     */
    public List<ScheduleItem> plan(List<ScheduleItem> items, List<List<InterestTag>> tags, ScheduleItem origin) {
        if (items.isEmpty() || (items.size() < 2 && origin == null)) {
            return items;
        }
        int dayStart = items.getFirst().visitTime().toSecondOfDay() / 60;
        int[] fromStart = origin == null ? null : fromOrigin(items, origin);
        return RouteOptimizer.optimize(items, tags, travelMinutes(items), dayStart, fromStart);
    }

    /** 화면 표시용 구간 이동 시간 ({@link TravelTimes#fromPrevious}). */
    public List<Integer> travelMinutesFromPrevious(List<ScheduleItem> items) {
        return travelTimes.fromPrevious(items);
    }

    /**
     * 화면 표시용 구간 이동 시간. 출발지가 있으면 첫 항목에 출발지에서 오는 시간(분, 올림)을 넣는다.
     * 둘 중 하나라도 좌표가 없으면 null.
     */
    public List<Integer> travelMinutesFromPrevious(List<ScheduleItem> items, ScheduleItem origin) {
        List<Integer> minutes = new ArrayList<>(travelTimes.fromPrevious(items));
        if (origin != null && !items.isEmpty() && hasCoordinates(origin) && hasCoordinates(items.getFirst())) {
            minutes.set(0, (int) Math.ceil(travelTimes.minutes(origin, items.getFirst())));
        }
        return minutes;
    }

    /** 출발지에서 각 항목까지의 이동 시간(분, 올림). 좌표가 없으면 0. */
    private int[] fromOrigin(List<ScheduleItem> items, ScheduleItem origin) {
        List<Leg> legs = items.stream().map(item -> new Leg(origin, item)).toList();
        List<Double> minutes = travelTimes.minutes(legs);
        int[] result = new int[items.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = (int) Math.ceil(minutes.get(i));
        }
        return result;
    }

    private static boolean hasCoordinates(ScheduleItem item) {
        return item.latitude() != null && item.longitude() != null;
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
