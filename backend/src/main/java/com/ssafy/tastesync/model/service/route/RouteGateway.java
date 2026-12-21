package com.ssafy.tastesync.model.service.route;

import java.math.BigDecimal;

/**
 * 두 지점 사이의 자동차 이동 시간. KakaoRouteGateway 가 카카오모빌리티 길찾기를 부르고,
 * 키가 없으면 FakeRouteGateway 가 늘 null 을 돌려 직선거리 추정을 쓰게 한다.
 */
public interface RouteGateway {

    /**
     * 자동차 이동 시간(초). 경로가 없거나(도로에서 먼 좌표 등) 호출에 실패하면 null 이다. 예외를 던지지 않는다.
     * 좌표 순서는 위도, 경도다.
     */
    Integer driveSeconds(BigDecimal fromLatitude, BigDecimal fromLongitude, BigDecimal toLatitude,
                         BigDecimal toLongitude);
}
