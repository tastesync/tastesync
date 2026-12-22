package com.ssafy.tastesync.model.service.route;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.springframework.stereotype.Component;

import com.ssafy.tastesync.config.ValidationProperties;
import com.ssafy.tastesync.model.dto.response.ScheduleItem;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 두 장소 사이 이동 시간(분). 일정 배치(RoutePlanner)와 일정 검진(TravelTimeRule)이 같은 값을 쓰도록 한 곳에서 계산한다
 * (회의: 검진 이동 시간 기준을 카카오로 변경).
 * <ul>
 *   <li>카카오 자동차 길찾기 시간을 쓴다. 방향마다 다를 수 있다 (A→B 와 B→A).</li>
 *   <li>카카오가 경로를 못 찾거나 호출이 (다시 물어도) 실패하면 하버사인 직선거리를 평균 속도(기본 30km/h)로 나눈 추정을 쓴다.</li>
 *   <li>둘 중 하나라도 좌표가 없거나 같은 항목이면 0 이다.</li>
 *   <li>여러 구간은 가상 스레드로 동시에 묻는다. 같은 구간은 KakaoRouteGateway 캐시에서 읽는다.</li>
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TravelTimes {

    private static final double EARTH_RADIUS_KM = 6371.0;

    private final RouteGateway routeGateway;
    private final ValidationProperties properties;

    /** 구간 하나 (from → to). */
    public record Leg(ScheduleItem from, ScheduleItem to) {
    }

    /** 구간마다 이동 시간(분, 소수). 반환 목록은 legs 와 같은 순서다. */
    public List<Double> minutes(List<Leg> legs) {
        List<Future<Integer>> pending = new ArrayList<>();
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (Leg leg : legs) {
                pending.add(skip(leg) ? null : executor.submit(() -> routeGateway.driveSeconds(
                        leg.from().latitude(), leg.from().longitude(), leg.to().latitude(), leg.to().longitude())));
            }
        }
        List<Double> minutes = new ArrayList<>();
        int estimated = 0;
        for (int i = 0; i < legs.size(); i++) {
            Leg leg = legs.get(i);
            if (skip(leg)) {
                minutes.add(0.0);
                continue;
            }
            Integer seconds = result(pending.get(i));
            if (seconds == null) {
                estimated++;
            }
            minutes.add(seconds == null ? estimateMinutes(leg.from(), leg.to()) : seconds / 60.0);
        }
        if (estimated > 0) {
            log.debug("이동 시간 {}구간 중 {}구간은 자동차 길찾기 없이 직선거리 추정", legs.size(), estimated);
        }
        return minutes;
    }

    /**
     * 화면 표시용: items[i] 를 앞 항목에서 오는 이동 시간(분, 올림). 첫 항목과 둘 중 하나라도 좌표가 없는 구간은 null.
     * 검진과 같은 구간이라 카카오 캐시를 함께 쓴다.
     */
    public List<Integer> fromPrevious(List<ScheduleItem> items) {
        List<Leg> legs = new ArrayList<>();
        for (int i = 1; i < items.size(); i++) {
            legs.add(new Leg(items.get(i - 1), items.get(i)));
        }
        List<Double> minutes = minutes(legs);
        List<Integer> result = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            boolean known = i > 0 && hasCoordinates(items.get(i - 1)) && hasCoordinates(items.get(i));
            result.add(known ? (int) Math.ceil(minutes.get(i - 1)) : null);
        }
        return result;
    }

    public double minutes(ScheduleItem from, ScheduleItem to) {
        return minutes(List.of(new Leg(from, to))).getFirst();
    }

    /** 직선거리 추정(분). 좌표가 없으면 0. */
    public double estimateMinutes(ScheduleItem from, ScheduleItem to) {
        if (!hasCoordinates(from) || !hasCoordinates(to)) {
            return 0;
        }
        return haversineKm(from, to) / properties.averageSpeedKmh() * 60;
    }

    private static boolean skip(Leg leg) {
        return leg.from() == leg.to() || !hasCoordinates(leg.from()) || !hasCoordinates(leg.to());
    }

    private static Integer result(Future<Integer> future) {
        try {
            return future.get();
        } catch (ExecutionException e) {
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    /** 두 장소 사이의 직선거리(km). 하버사인 공식. */
    private static double haversineKm(ScheduleItem from, ScheduleItem to) {
        double lat1 = Math.toRadians(from.latitude().doubleValue());
        double lat2 = Math.toRadians(to.latitude().doubleValue());
        double dLat = lat2 - lat1;
        double dLng = Math.toRadians(to.longitude().doubleValue() - from.longitude().doubleValue());
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(lat1) * Math.cos(lat2) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(a));
    }

    private static boolean hasCoordinates(ScheduleItem item) {
        return item.latitude() != null && item.longitude() != null;
    }
}
