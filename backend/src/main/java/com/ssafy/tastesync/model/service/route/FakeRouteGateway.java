package com.ssafy.tastesync.model.service.route;

import java.math.BigDecimal;

import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;

/** 카카오 REST API 키가 없을 때(테스트·키 없는 개발) 쓴다. 늘 null 이라 RoutePlanner 가 직선거리 추정을 쓴다. */
@Component
@ConditionalOnExpression("'${route.rest-api-key:}' == ''")
public class FakeRouteGateway implements RouteGateway {

    @Override
    public Integer driveSeconds(BigDecimal fromLatitude, BigDecimal fromLongitude, BigDecimal toLatitude,
                                BigDecimal toLongitude) {
        return null;
    }
}
