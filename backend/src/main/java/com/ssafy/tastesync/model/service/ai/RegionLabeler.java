package com.ssafy.tastesync.model.service.ai;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import com.ssafy.tastesync.model.service.ai.dto.AiPlanInput;
import com.ssafy.tastesync.model.service.ai.dto.Candidate;
import com.ssafy.tastesync.model.service.ai.dto.CandidateSet;
import com.ssafy.tastesync.model.service.ai.dto.Region;

/**
 * 후보를 좌표로 4개 권역(R1~R4)으로 나눠 AI 입력을 만든다 (회의: 권역 표시 방식, 권역 4개).
 * <p>
 * AI 는 위도·경도 숫자로 거리를 잘 가늠하지 못해 먼 장소끼리 고르는 일이 잦다. 서버가 가까운 후보끼리 같은 권역 이름을 붙이고,
 * 프롬프트에서 "한 대안은 한 권역에서" 고르게 한다. 방문 순서와 시각은 이후 RoutePlanner 가 정한다.
 * <ul>
 *   <li>k-means (k = 4, 후보가 적으면 후보 수). 경도 거리는 cos(위도)를 곱해 km 비율을 맞춘다.</li>
 *   <li>시작 중심은 "전체 중심에서 가장 먼 후보 → 이미 고른 중심들에서 가장 먼 후보" 순이라 결과가 매번 같다.</li>
 *   <li>권역 이름은 중심 경도가 작은(서쪽) 순서로 R1, R2 …. 좌표가 없는 후보는 권역이 null 이다.</li>
 * </ul>
 */
public final class RegionLabeler {

    static final int REGION_COUNT = 4;
    private static final int MAX_ITERATIONS = 50;

    private RegionLabeler() {
    }

    public static AiPlanInput input(CandidateSet set) {
        List<Candidate> candidates = set.candidates();
        List<Integer> located = new ArrayList<>();
        for (int i = 0; i < candidates.size(); i++) {
            if (candidates.get(i).latitude() != null && candidates.get(i).longitude() != null) {
                located.add(i);
            }
        }
        int k = Math.min(REGION_COUNT, located.size());
        if (k == 0) {
            return new AiPlanInput(candidates, set.preferences());
        }
        double cosLat = Math.cos(Math.toRadians(located.stream()
                .mapToDouble(i -> candidates.get(i).latitude().doubleValue()).average().orElse(0)));
        double[][] points = new double[located.size()][];
        for (int p = 0; p < located.size(); p++) {
            Candidate candidate = candidates.get(located.get(p));
            points[p] = new double[] {candidate.longitude().doubleValue() * cosLat, candidate.latitude().doubleValue()};
        }

        int[] cluster = kMeans(points, k);
        double[][] centers = centers(points, cluster, k);
        // 서→동 순으로 이름을 붙인다
        Integer[] byWest = new Integer[k];
        for (int c = 0; c < k; c++) {
            byWest[c] = c;
        }
        // 같은 좌표가 많아 빈 권역이 생기면 맨 뒤로 보내고 목록에서 뺀다
        Arrays.sort(byWest, Comparator.comparingDouble(c -> centers[c] == null ? Double.MAX_VALUE : centers[c][0]));
        String[] names = new String[k];
        for (int rank = 0; rank < k; rank++) {
            names[byWest[rank]] = "R" + (rank + 1);
        }

        List<Candidate> labeled = new ArrayList<>(candidates);
        int[] counts = new int[k];
        for (int p = 0; p < located.size(); p++) {
            labeled.set(located.get(p), candidates.get(located.get(p)).withRegion(names[cluster[p]]));
            counts[cluster[p]]++;
        }
        List<Region> regions = new ArrayList<>();
        for (int rank = 0; rank < k; rank++) {
            int c = byWest[rank];
            if (counts[c] == 0) {
                continue;
            }
            regions.add(new Region(names[c], nearest(centers, c, names), counts[c]));
        }
        return new AiPlanInput(labeled, set.preferences(), regions);
    }

    private static int[] kMeans(double[][] points, int k) {
        double[][] centers = initialCenters(points, k);
        int[] cluster = new int[points.length];
        for (int iteration = 0; iteration < MAX_ITERATIONS; iteration++) {
            boolean changed = false;
            for (int p = 0; p < points.length; p++) {
                int best = 0;
                for (int c = 1; c < k; c++) {
                    if (distance(points[p], centers[c]) < distance(points[p], centers[best])) {
                        best = c;
                    }
                }
                changed |= iteration == 0 || cluster[p] != best;
                cluster[p] = best;
            }
            if (!changed) {
                break;
            }
            double[][] next = centers(points, cluster, k);
            for (int c = 0; c < k; c++) {
                if (next[c] != null) {
                    centers[c] = next[c];
                }
            }
        }
        return cluster;
    }

    /** 전체 중심에서 가장 먼 점, 그다음은 고른 중심들과의 최소 거리가 가장 큰 점. */
    private static double[][] initialCenters(double[][] points, int k) {
        double[] mean = new double[2];
        for (double[] point : points) {
            mean[0] += point[0] / points.length;
            mean[1] += point[1] / points.length;
        }
        double[][] centers = new double[k][];
        for (int c = 0; c < k; c++) {
            double bestDistance = -1;
            for (double[] point : points) {
                double nearestCenter = c == 0 ? distance(point, mean) : Double.MAX_VALUE;
                for (int chosen = 0; chosen < c; chosen++) {
                    nearestCenter = Math.min(nearestCenter, distance(point, centers[chosen]));
                }
                if (nearestCenter > bestDistance) {
                    bestDistance = nearestCenter;
                    centers[c] = point.clone();
                }
            }
        }
        return centers;
    }

    /** 권역별 평균 좌표. 빈 권역은 null. */
    private static double[][] centers(double[][] points, int[] cluster, int k) {
        double[][] sums = new double[k][2];
        int[] counts = new int[k];
        for (int p = 0; p < points.length; p++) {
            sums[cluster[p]][0] += points[p][0];
            sums[cluster[p]][1] += points[p][1];
            counts[cluster[p]]++;
        }
        double[][] centers = new double[k][];
        for (int c = 0; c < k; c++) {
            if (counts[c] > 0) {
                centers[c] = new double[] {sums[c][0] / counts[c], sums[c][1] / counts[c]};
            }
        }
        return centers;
    }

    private static String nearest(double[][] centers, int from, String[] names) {
        String nearest = null;
        double best = Double.MAX_VALUE;
        for (int c = 0; c < centers.length; c++) {
            if (c != from && centers[c] != null && centers[from] != null && distance(centers[from], centers[c]) < best) {
                best = distance(centers[from], centers[c]);
                nearest = names[c];
            }
        }
        return nearest;
    }

    private static double distance(double[] a, double[] b) {
        double dx = a[0] - b[0];
        double dy = a[1] - b[1];
        return dx * dx + dy * dy;
    }
}
