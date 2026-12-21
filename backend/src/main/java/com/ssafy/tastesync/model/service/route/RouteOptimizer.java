package com.ssafy.tastesync.model.service.route;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import com.ssafy.tastesync.model.dto.enums.InterestTag;
import com.ssafy.tastesync.model.dto.response.ScheduleItem;

/**
 * 하루 장소(최대 6곳)의 방문 순서와 시각을 정한다. 순서는 모두(최대 720가지) 따져 보고 아래 기준을 차례로 비교한다.
 * 앞 기준이 같을 때만 다음 기준을 본다.
 * <ol>
 *   <li><b>시간대 배치</b>
 *     <ol>
 *       <li>야경 장소가 끝에 몰려 있지 않은 수 (야경 장소가 도착점이다. 야경 뒤에 다른 장소를 두지 않는다)</li>
 *       <li>식사 시간을 넘긴 분: 첫 맛집은 점심(11:30~13:30), 둘째 맛집은 저녁(17:30~19:30)에 시작해야 한다.
 *           맛집이 없으면 첫 카페가 점심 자리다</li>
 *       <li>기다린 분: 식사 시간이 열릴 때까지 기다린 시간 (야경 18:00 대기는 순서와 무관해 세지 않는다).
 *           하루를 맛집으로 시작해 점심까지 기다리는 순서를 피한다</li>
 *       <li>맛집·카페가 연달아 붙은 횟수</li>
 *     </ol>
 *   </li>
 *   <li><b>출발점·도착점</b>: 양 끝이 가장 먼 두 장소에서 모자란 정도. 야경이 있으면 출발점이 도착점에서 가장 먼 장소인지,
 *       없으면 출발·도착점이 서로 가장 먼 두 장소인지 (왕복 이동 시간 차이, 분)</li>
 *   <li><b>총 이동 시간</b> (분)</li>
 * </ol>
 * 모두 같으면 원래(AI) 순서에 가까운 쪽(사전 순으로 먼저 나오는 순서)을 고른다.
 * <p>
 * 시각: 첫 장소는 dayStartMinutes 에 시작한다. 다음 장소는 앞 장소 종료 + 이동 시간을 5분 단위로 올린 시각에 도착하고,
 * 식사·야경 시간이 아직 안 열렸으면 열릴 때까지 기다린다. 자정을 넘기면 23:55 로 둔다.
 */
final class RouteOptimizer {

    private static final int LUNCH_OPEN = 11 * 60 + 30;
    private static final int LUNCH_CLOSE = 13 * 60 + 30;
    private static final int DINNER_OPEN = 17 * 60 + 30;
    private static final int DINNER_CLOSE = 19 * 60 + 30;
    private static final int NIGHT_OPEN = 18 * 60;
    private static final int TIME_STEP_MINUTES = 5;
    private static final int LAST_MINUTE_OF_DAY = 23 * 60 + 55;

    private RouteOptimizer() {
    }

    /**
     * @param items           AI 순서의 항목 (좌표·체류 시간이 채워져 있다)
     * @param tags            items 와 같은 순서의 관심 분야 태그
     * @param travelMinutes   travelMinutes[i][j] = i 에서 j 로 가는 이동 시간(분, 정수로 올린 값)
     * @param dayStartMinutes 첫 장소 시작 시각(자정부터 분)
     * @return 새 순서의 항목. sortOrder 는 1부터, visitTime 은 새로 계산한 값
     */
    static List<ScheduleItem> optimize(List<ScheduleItem> items, List<List<InterestTag>> tags, int[][] travelMinutes,
                                       int dayStartMinutes) {
        int n = items.size();
        Plan context = new Plan(items, tags, travelMinutes, dayStartMinutes);
        int[] order = new int[n];
        for (int i = 0; i < n; i++) {
            order[i] = i;
        }
        int[] best = order.clone();
        long[] bestScore = context.score(order);
        while (nextPermutation(order)) {
            long[] score = context.score(order);
            if (compare(score, bestScore) < 0) {
                bestScore = score;
                best = order.clone();
            }
        }
        return context.toItems(best);
    }

    private static int compare(long[] a, long[] b) {
        for (int i = 0; i < a.length; i++) {
            if (a[i] != b[i]) {
                return Long.compare(a[i], b[i]);
            }
        }
        return 0;
    }

    /** 사전 순 다음 순열. 마지막이면 false. */
    private static boolean nextPermutation(int[] order) {
        int i = order.length - 2;
        while (i >= 0 && order[i] >= order[i + 1]) {
            i--;
        }
        if (i < 0) {
            return false;
        }
        int j = order.length - 1;
        while (order[j] <= order[i]) {
            j--;
        }
        swap(order, i, j);
        for (int left = i + 1, right = order.length - 1; left < right; left++, right--) {
            swap(order, left, right);
        }
        return true;
    }

    private static void swap(int[] order, int i, int j) {
        int temp = order[i];
        order[i] = order[j];
        order[j] = temp;
    }

    private static int roundUp(int minutes) {
        return (minutes + TIME_STEP_MINUTES - 1) / TIME_STEP_MINUTES * TIME_STEP_MINUTES;
    }

    /** 한 대안의 고정 정보. score 와 toItems 가 같은 시각 계산(schedule)을 쓴다. */
    private static final class Plan {

        private final List<ScheduleItem> items;
        private final int[][] travel;
        private final int dayStart;
        private final boolean[] restaurant;
        private final boolean[] cafe;
        private final boolean[] night;
        private final int nightCount;
        private final boolean cafeIsLunch;

        Plan(List<ScheduleItem> items, List<List<InterestTag>> tags, int[][] travel, int dayStart) {
            this.items = items;
            this.travel = travel;
            this.dayStart = dayStart;
            int n = items.size();
            restaurant = new boolean[n];
            cafe = new boolean[n];
            night = new boolean[n];
            int nights = 0;
            boolean anyRestaurant = false;
            for (int i = 0; i < n; i++) {
                restaurant[i] = tags.get(i).contains(InterestTag.RESTAURANT);
                cafe[i] = !restaurant[i] && tags.get(i).contains(InterestTag.CAFE);
                night[i] = tags.get(i).contains(InterestTag.NIGHT_VIEW);
                nights += night[i] ? 1 : 0;
                anyRestaurant |= restaurant[i];
            }
            nightCount = nights;
            cafeIsLunch = !anyRestaurant;
        }

        /** 시작 시각(분) 배열과 시간대 점수 [늦은 분, 연달은 식사, 기다린 분, 총 이동 분]. */
        private long[] schedule(int[] order, int[] starts) {
            long late = 0;
            long adjacentFood = 0;
            long waited = 0;
            long drive = 0;
            int meals = 0;
            int previousEnd = 0;
            for (int k = 0; k < order.length; k++) {
                int index = order[k];
                int arrival = dayStart;
                if (k > 0) {
                    int previous = order[k - 1];
                    drive += travel[previous][index];
                    arrival = roundUp(previousEnd + travel[previous][index]);
                    boolean food = restaurant[index] || cafe[index];
                    boolean previousFood = restaurant[previous] || cafe[previous];
                    adjacentFood += food && previousFood ? 1 : 0;
                }
                int open = arrival;
                int close = Integer.MAX_VALUE;
                if (restaurant[index] || (cafeIsLunch && cafe[index] && meals == 0)) {
                    meals++;
                    if (meals == 1) {
                        open = LUNCH_OPEN;
                        close = LUNCH_CLOSE;
                    } else if (meals == 2) {
                        open = DINNER_OPEN;
                        close = DINNER_CLOSE;
                    }
                }
                if (night[index]) {
                    open = Math.max(open, NIGHT_OPEN);
                }
                int start = Math.max(arrival, open);
                // 야경(18:00)까지 기다리는 시간은 순서와 상관없이 생기므로 세지 않는다.
                // 세면 이동이 긴 순서일수록 늦게 도착해 덜 기다려 점수가 좋아지는 역전이 생긴다
                if (!night[index]) {
                    waited += start - arrival;
                }
                late += Math.max(0, start - close);
                starts[k] = start;
                previousEnd = start + items.get(index).stayMinutes();
            }
            return new long[] {late, adjacentFood, waited, drive};
        }

        long[] score(int[] order) {
            long[] timing = schedule(order, new int[order.length]);
            return new long[] {nightNotAtEnd(order), timing[0], timing[2], timing[1], endpointGap(order), timing[3]};
        }

        /** 야경 장소가 끝 nightCount 자리 밖에 있는 수. */
        private long nightNotAtEnd(int[] order) {
            long count = 0;
            for (int k = 0; k < order.length - nightCount; k++) {
                count += night[order[k]] ? 1 : 0;
            }
            return count;
        }

        /** 양 끝이 "가장 먼 두 장소"에서 모자란 왕복 이동 시간(분). 0 이면 규칙대로다. */
        private long endpointGap(int[] order) {
            int first = order[0];
            int last = order[order.length - 1];
            long farthest = 0;
            if (nightCount > 0) {
                // 도착점(야경)에서 가장 먼, 야경이 아닌 장소가 출발점이어야 한다
                boolean anyDay = false;
                for (int i = 0; i < order.length; i++) {
                    if (!night[i] && i != last) {
                        anyDay = true;
                        farthest = Math.max(farthest, roundTrip(i, last));
                    }
                }
                if (!anyDay) {
                    return 0;
                }
                return night[first] ? farthest : farthest - roundTrip(first, last);
            }
            for (int i = 0; i < order.length; i++) {
                for (int j = i + 1; j < order.length; j++) {
                    farthest = Math.max(farthest, roundTrip(i, j));
                }
            }
            return farthest - roundTrip(first, last);
        }

        private long roundTrip(int i, int j) {
            return (long) travel[i][j] + travel[j][i];
        }

        List<ScheduleItem> toItems(int[] order) {
            int[] starts = new int[order.length];
            schedule(order, starts);
            List<ScheduleItem> result = new ArrayList<>();
            for (int k = 0; k < order.length; k++) {
                ScheduleItem item = items.get(order[k]);
                int start = Math.min(starts[k], LAST_MINUTE_OF_DAY);
                result.add(new ScheduleItem(item.itemId(), k + 1, item.attractionNo(), item.placeName(), item.address(),
                        item.latitude(), item.longitude(), LocalTime.of(start / 60, start % 60), item.stayMinutes(),
                        item.cost()));
            }
            return result;
        }
    }
}
