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
 *   <li>짧은 시간에 약 50번을 넘게 부르면 카카오가 거절한다(400, code -10). 대안 2개면 60구간이라, 호출 시작을
 *       {@link #CALL_INTERVAL_NANOS} 간격으로 띄우고 거절되면 잠깐 쉬었다가 {@link #MAX_RETRIES}번까지 다시 묻는다.</li>
 *   <li>결과(경로 없음 포함)는 좌표 쌍으로 메모리에 캐시한다.</li>
 *   <li>끝내 실패한 구간은 {@link #FAILURE_MEMORY} 동안 다시 묻지 않고 null 을 돌려준다. 대안을 만들 때는 직선거리 추정,
 *       확정할 때는 카카오 시간으로 계산돼 "통과" 대안이 확정에서 막히는 일을 막는다.</li>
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
    /** 카카오 오류 코드: 호출 한도를 넘음. */
    private static final int LIMIT_EXCEEDED = -10;
    private static final int MAX_RETRIES = 2;
    /** 호출 시작 간격. 1초에 약 30번. */
    private static final long CALL_INTERVAL_NANOS = Duration.ofMillis(33).toNanos();
    private static final Duration RETRY_DELAY = Duration.ofSeconds(1);
    /** 실패한 구간을 기억하는 시간. 대안을 보고 확정하기까지 넉넉한 시간이다. */
    private static final Duration FAILURE_MEMORY = Duration.ofMinutes(30);

    private final RouteProperties properties;
    private final JsonMapper jsonMapper;
    private final RestClient restClient;
    private final Duration retryDelay;
    private final Map<String, Integer> cache = new ConcurrentHashMap<>();
    /** 구간 → 실패한 시각(System.nanoTime). */
    private final Map<String, Long> failures = new ConcurrentHashMap<>();
    private long nextCallAt = System.nanoTime();

    @Autowired
    public KakaoRouteGateway(RouteProperties properties, JsonMapper jsonMapper) {
        this(properties, jsonMapper, RestClient.builder().requestFactory(timeoutRequestFactory(properties)),
                RETRY_DELAY);
    }

    /** 테스트가 가짜 서버(MockRestServiceServer)를 묶은 builder 와 짧은 재시도 간격을 넘긴다. */
    KakaoRouteGateway(RouteProperties properties, JsonMapper jsonMapper, RestClient.Builder builder,
                      Duration retryDelay) {
        this.properties = properties;
        this.jsonMapper = jsonMapper;
        this.restClient = builder.build();
        this.retryDelay = retryDelay;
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
        if (failedRecently(key)) {
            return null;
        }
        Integer seconds = request(origin, destination);
        if (seconds == null) {
            if (failures.size() >= properties.cacheSize()) {
                failures.clear();
            }
            failures.put(key, System.nanoTime());
            return null;
        }
        if (cache.size() >= properties.cacheSize()) {
            cache.clear();
        }
        cache.put(key, seconds);
        return seconds == NO_ROUTE ? null : seconds;
    }

    private boolean failedRecently(String key) {
        Long failedAt = failures.get(key);
        return failedAt != null && System.nanoTime() - failedAt < FAILURE_MEMORY.toNanos();
    }

    /** 초, 경로 없음이면 NO_ROUTE, 호출 실패면 null. 호출 한도로 거절되면 쉬었다가 다시 묻는다. */
    private Integer request(String origin, String destination) {
        try {
            for (int attempt = 0; attempt < MAX_RETRIES; attempt++) {
                try {
                    return call(origin, destination);
                } catch (LimitExceededException e) {
                    Thread.sleep(retryDelay);
                }
            }
            return call(origin, destination);
        } catch (LimitExceededException e) {
            log.warn("카카오 길찾기 호출 한도 초과, 직선거리 추정을 쓴다: {} → {}", origin, destination);
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    /** 앞 호출 시작에서 CALL_INTERVAL_NANOS 만큼 지날 때까지 기다린다. */
    private void awaitTurn() throws InterruptedException {
        long waitNanos;
        synchronized (this) {
            long now = System.nanoTime();
            long turn = Math.max(now, nextCallAt);
            nextCallAt = turn + CALL_INTERVAL_NANOS;
            waitNanos = turn - now;
        }
        Thread.sleep(Duration.ofNanos(waitNanos));
    }

    private Integer call(String origin, String destination) throws InterruptedException {
        awaitTurn();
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
            if (isLimitExceeded(e)) {
                throw new LimitExceededException();
            }
            // 응답 본문에는 카카오 오류 코드·메시지만 있다 (키는 요청 헤더에만 있어 남지 않는다)
            log.warn("카카오 길찾기 실패 {} → {}: {} {}", origin, destination, e.getStatusCode().value(),
                    e.getResponseBodyAsString());
            return null;
        } catch (RestClientException | JacksonException e) {
            log.warn("카카오 길찾기 실패, 직선거리 추정을 쓴다: {}", e.getClass().getSimpleName());
            return null;
        }
    }

    private boolean isLimitExceeded(RestClientResponseException e) {
        try {
            return e.getStatusCode().value() == 429
                    || jsonMapper.readTree(e.getResponseBodyAsString()).path("code").asInt(0) == LIMIT_EXCEEDED;
        } catch (JacksonException ignored) {
            return false;
        }
    }

    /** 카카오 호출 한도를 넘어 거절됨. */
    private static final class LimitExceededException extends RuntimeException {
    }

    /** 카카오 좌표 형식 "경도,위도". 캐시 키가 흔들리지 않게 소수 6자리(약 0.1m)로 맞춘다. */
    private static String point(BigDecimal longitude, BigDecimal latitude) {
        return longitude.setScale(6, RoundingMode.HALF_UP).toPlainString() + ","
                + latitude.setScale(6, RoundingMode.HALF_UP).toPlainString();
    }
}
