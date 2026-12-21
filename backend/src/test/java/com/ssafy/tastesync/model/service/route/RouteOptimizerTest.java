package com.ssafy.tastesync.model.service.route;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.ssafy.tastesync.model.dto.enums.InterestTag;
import com.ssafy.tastesync.model.dto.response.ScheduleItem;

/**
 * 순서 기준: 시간대 배치(식사·야경) → 출발·도착점(야경이 끝, 가장 먼 두 곳이 양 끝) → 총 이동 시간.
 * 장소는 일직선 위 위치(분)로 두고, 이동 시간 = 위치 차이로 만든다.
 */
class RouteOptimizerTest {

    private static final int NINE = 9 * 60;

    @Test
    void optimize_noNightView_farthestTwoAtEndsAndShortestDrive() {
        // 위치: 101=10, 102=30, 103=0, 104=20 (AI 순서). 가장 먼 두 곳은 103(0)과 102(30)
        Day day = new Day().add(101, 10, 60).add(102, 30, 60).add(103, 0, 60).add(104, 20, 60);

        List<Long> order = numbers(day.optimize(NINE));

        assertThat(List.of(order.getFirst(), order.getLast())).containsExactlyInAnyOrder(102L, 103L);
        assertThat(order).isIn(List.of(103L, 101L, 104L, 102L), List.of(102L, 104L, 101L, 103L));
    }

    @Test
    void optimize_nightView_isLastAfterSixAndStartIsFarthestFromIt() {
        // 야경 105 는 위치 0. 야경이 아닌 곳 중 105 에서 가장 먼 곳은 102(40)
        Day day = new Day().add(105, 0, 60, InterestTag.NIGHT_VIEW).add(101, 10, 60).add(102, 40, 60).add(103, 20, 60);

        List<ScheduleItem> items = day.optimize(NINE);

        assertThat(items.getLast().attractionNo()).isEqualTo(105L);
        assertThat(items.getLast().visitTime()).isAfterOrEqualTo(LocalTime.of(18, 0));
        assertThat(items.getFirst().attractionNo()).isEqualTo(102L);
        assertThat(items.getFirst().visitTime()).isEqualTo(LocalTime.of(9, 0));
    }

    @Test
    void optimize_lunchWindowBeatsShorterDrive() {
        // 이동만 보면 맛집(104, 위치 0)이 첫 장소가 되지만 09:00 은 점심이 아니다
        Day day = new Day().add(104, 0, 60, InterestTag.RESTAURANT).add(101, 5, 90).add(102, 10, 90).add(103, 15, 90);

        List<ScheduleItem> items = day.optimize(NINE);
        ScheduleItem lunch = items.stream().filter(item -> item.attractionNo() == 104L).findFirst().orElseThrow();

        assertThat(lunch.visitTime()).isBetween(LocalTime.of(11, 30), LocalTime.of(13, 30));
        assertThat(items.getFirst().attractionNo()).isNotEqualTo(104L);
    }

    @Test
    void optimize_secondRestaurantIsDinner() {
        Day day = new Day()
                .add(101, 0, 120).add(102, 5, 60, InterestTag.RESTAURANT).add(103, 10, 120)
                .add(104, 15, 120).add(105, 20, 60, InterestTag.RESTAURANT).add(106, 25, 90);

        List<ScheduleItem> items = day.optimize(NINE);
        List<LocalTime> meals = items.stream().filter(item -> item.attractionNo() == 102L || item.attractionNo() == 105L)
                .map(ScheduleItem::visitTime).toList();

        assertThat(meals.getFirst()).isBetween(LocalTime.of(11, 30), LocalTime.of(13, 30));
        assertThat(meals.getLast()).isBetween(LocalTime.of(17, 30), LocalTime.of(19, 30));
    }

    @Test
    void optimize_restaurantAndCafeNotNextToEachOther() {
        Day day = new Day().add(101, 0, 90).add(102, 1, 60, InterestTag.RESTAURANT).add(103, 2, 50, InterestTag.CAFE)
                .add(104, 30, 90);

        List<Long> order = numbers(day.optimize(NINE));

        assertThat(Math.abs(order.indexOf(102L) - order.indexOf(103L))).isGreaterThan(1);
    }

    @Test
    void optimize_nightViewStaysLastEvenIfFoodMustBeAdjacent_andDayDoesNotStartWaitingForLunch() {
        // 실제 사례: 맛집 2·카페 1·역사 1·야경 1. 맛집·카페를 떼어 놓으려고 카페를 야경 뒤(21:40)에 두거나
        // 맛집으로 하루를 시작해 11:30 까지 기다리면 안 된다
        Day day = new Day().add(101, 0, 60, InterestTag.RESTAURANT).add(102, 10, 90, InterestTag.HISTORY)
                .add(103, 20, 60, InterestTag.RESTAURANT).add(104, 30, 90, InterestTag.NIGHT_VIEW)
                .add(105, 40, 50, InterestTag.CAFE);

        List<ScheduleItem> items = day.optimize(NINE);

        assertThat(items.getLast().attractionNo()).isEqualTo(104L);
        assertThat(items.getFirst().visitTime()).isEqualTo(LocalTime.of(9, 0));
        assertThat(items.getFirst().attractionNo()).isNotIn(101L, 103L);
        List<LocalTime> meals = items.stream().filter(item -> item.attractionNo() == 101L || item.attractionNo() == 103L)
                .map(ScheduleItem::visitTime).sorted().toList();
        assertThat(meals.getFirst()).isBetween(LocalTime.of(11, 30), LocalTime.of(13, 30));
        assertThat(meals.getLast()).isBetween(LocalTime.of(17, 30), LocalTime.of(19, 30));
    }

    @Test
    void optimize_allSame_keepsAiOrderAndPacksTimes() {
        Day day = new Day().add(101, 0, 60).add(102, 0, 30).add(103, 0, 45).add(104, 0, 60);

        List<ScheduleItem> items = day.optimize(NINE);

        assertThat(numbers(items)).containsExactly(101L, 102L, 103L, 104L);
        assertThat(items).extracting(ScheduleItem::visitTime).containsExactly(
                LocalTime.of(9, 0), LocalTime.of(10, 0), LocalTime.of(10, 30), LocalTime.of(11, 15));
        assertThat(items).extracting(ScheduleItem::sortOrder).containsExactly(1, 2, 3, 4);
    }

    @Test
    void optimize_travelRoundedUpToFiveMinutes() {
        Day day = new Day().add(101, 0, 60).add(102, 7, 60);

        List<ScheduleItem> items = day.optimize(NINE);

        // 10:00 + 7분 → 10:10
        assertThat(items.get(1).visitTime()).isEqualTo(LocalTime.of(10, 10));
    }

    private static List<Long> numbers(List<ScheduleItem> items) {
        return items.stream().map(ScheduleItem::attractionNo).toList();
    }

    /** 일직선 위 장소들. 이동 시간(분) = 위치 차이. */
    private static final class Day {

        private final List<ScheduleItem> items = new ArrayList<>();
        private final List<List<InterestTag>> tags = new ArrayList<>();
        private final List<Integer> positions = new ArrayList<>();

        Day add(long no, int position, int stayMinutes, InterestTag... tagList) {
            items.add(new ScheduleItem(null, items.size() + 1, no, "장소" + no, null, BigDecimal.ONE, BigDecimal.ONE,
                    LocalTime.of(9, 0), stayMinutes, 0));
            tags.add(tagList.length == 0 ? List.of(InterestTag.SEA) : List.of(tagList));
            positions.add(position);
            return this;
        }

        List<ScheduleItem> optimize(int dayStart) {
            int n = items.size();
            int[][] travel = new int[n][n];
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    travel[i][j] = Math.abs(positions.get(i) - positions.get(j));
                }
            }
            return RouteOptimizer.optimize(items, tags, travel, dayStart);
        }
    }
}
