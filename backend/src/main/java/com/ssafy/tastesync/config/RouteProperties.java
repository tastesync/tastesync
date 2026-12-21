package com.ssafy.tastesync.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 자동차 길찾기 설정 (카카오모빌리티 길찾기 API). restApiKey 가 비어 있으면 FakeRouteGateway(직선거리 추정)를 쓴다.
 *
 * @param baseUrl        카카오모빌리티 길찾기 주소. 기본 https://apis-navi.kakaomobility.com
 * @param restApiKey     카카오 앱의 REST API 키. .env 의 KAKAO_REST_API_KEY (지도용 JavaScript 키와 다르다)
 * @param timeoutSeconds 한 구간 호출의 연결·응답 대기 시간. 기본 3
 * @param cacheSize      구간 이동 시간 메모리 캐시 최대 개수. 기본 50000
 */
@ConfigurationProperties(prefix = "route")
public record RouteProperties(String baseUrl, String restApiKey, int timeoutSeconds, int cacheSize) {
}
