package com.ssafy.tastesync.model.service.route;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.ssafy.tastesync.config.RouteProperties;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 카카오모빌리티 자동차 길찾기 (GET /v1/directions, summary=true). REST API 키가 있을 때만 뜬다.
 * <ul>
 *   <li>좌표는 경도,위도 순서로 보내고, routes[0].summary.duration(초)을 쓴다.</li>
 *   <li>result_code 0 이 아니면 경로 없음(예: 103 도로를 탐색할 수 없음)으로 보고 null. 104(5m 이내)는 0초다.</li>
 *   <li>다중 목적지 API 는 반경 10km 를 넘는 목적지를 받지 않아(304) 제주 전역에 쓸 수 없다. 그래서 구간마다 한 번씩 부른다.</li>
 *   <li>결과(경로 없음 포함)는 좌표 쌍으로 메모리에 캐시한다. 연결 실패·시간 초과는 캐시하지 않는다.</li>
 *   <li>키와 응답 원문은 로그에 남기지 않는다.</li>
 * </ul>
 */
@Slf4j
@Component
@ConditionalOnExpression("'${route.rest-api-key:}' != ''")
public class KakaoRouteGateway implements RouteGateway {

    private static final int SUCCESS = 0;
    private static final int TOO_CLOSE = 104;
    private static final int NO_ROUTE = -1;

    private final RouteProperties properties;
    private final JsonMapper jsonMapper;
    private final RestClient restClient;
    private final Map<String, Integer> cache = new ConcurrentHashMap<>();

    @Autowired
    public KakaoRouteGateway(RouteProperties properties, JsonMapper jsonMapper) {
        this(properties, jsonMapper, RestClient.builder().requestFactory(timeoutRequestFactory(properties)));
    }

    /** 테스트가 가짜 서버(MockRestServiceServer)를 묶은 builder 를 넘긴다. */
    KakaoRouteGateway(RouteProperties properties, JsonMapper jsonMapper, RestClient.Builder builder) {
        this.properties = properties;
        this.jsonMapper = jsonMapper;
        this.restClient = builder.build();
    }

    private static JdkClientHttpRequestFactory timeoutRequestFactory(RouteProperties properties) {
        Duration timeout = Duration.ofSeconds(properties.timeoutSeconds());
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(timeout).build());
        requestFactory.setReadTimeout(timeout);
        return requestFactory;
    }

    @Override
    public Integer driveSeconds(BigDecimal fromLatitude, BigDecimal fromLongitude, BigDecimal toLatitude,
                                BigDecimal toLongitude) {
        String origin = point(fromLongitude, fromLatitude);
        String destination = point(toLongitude, toLatitude);
        String key = origin + ">" + destination;
        Integer cached = cache.get(key);
        if (cached != null) {
            return cached == NO_ROUTE ? null : cached;
        }
        Integer seconds = request(origin, destination);
        if (seconds == null) {
            return null;
        }
        if (cache.size() >= properties.cacheSize()) {
            cache.clear();
        }
        cache.put(key, seconds);
        return seconds == NO_ROUTE ? null : seconds;
    }

    /** 초, 경로 없음이면 NO_ROUTE, 호출 실패면 null. */
    private Integer request(String origin, String destination) {
        try {
            String body = restClient.get()
                    .uri(properties.baseUrl().replaceAll("/+$", "")
                            + "/v1/directions?origin={origin}&destination={destination}&summary=true", origin, destination)
                    .header("Authorization", "KakaoAK " + properties.restApiKey())
                    .retrieve()
                    .body(String.class);
            JsonNode route = jsonMapper.readTree(body == null ? "" : body).path("routes").path(0);
            int resultCode = route.path("result_code").asInt(NO_ROUTE);
            if (resultCode == SUCCESS) {
                return route.path("summary").path("duration").asInt();
            }
            return resultCode == TOO_CLOSE ? 0 : NO_ROUTE;
        } catch (RestClientResponseException e) {
            // 응답 본문에는 카카오 오류 코드·메시지만 있다 (키는 요청 헤더에만 있어 남지 않는다)
            log.warn("카카오 길찾기 실패 {} → {}: {} {}", origin, destination, e.getStatusCode().value(),
                    e.getResponseBodyAsString());
            return null;
        } catch (RestClientException | JacksonException e) {
            log.warn("카카오 길찾기 실패, 직선거리 추정을 쓴다: {}", e.getClass().getSimpleName());
            return null;
        }
    }

    /** 카카오 좌표 형식 "경도,위도". 캐시 키가 흔들리지 않게 소수 6자리(약 0.1m)로 맞춘다. */
    private static String point(BigDecimal longitude, BigDecimal latitude) {
        return longitude.setScale(6, RoundingMode.HALF_UP).toPlainString() + ","
                + latitude.setScale(6, RoundingMode.HALF_UP).toPlainString();
    }
}
