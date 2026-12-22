package com.ssafy.tastesync.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * AI 대안 설정. (B 담당) 연결은 SSAFY GMS 를 쓴다. apiKey 가 비어 있으면 FakeAiGateway 를 쓴다.
 *
 * @param dailyLimit     회원별 하루 호출 횟수. 기본 20
 * @param timeoutSeconds 응답 대기 시간. 기본 30
 * @param retryLimit     형식 오류 시 재요청 횟수. 기본 1
 * @param candidateLimit AI 에 보낼 후보 장소 수. 기본 30
 * @param minCandidates  후보가 이보다 적으면 I006. 기본 5
 * @param baseUrl        GMS 주소. .env 의 AI_BASE_URL
 * @param apiKey         GMS 키. .env 의 AI_API_KEY
 * @param model          모델 이름. .env 의 AI_MODEL
 * @param areaRadiusKm    후보 지역 반경(km). 기본 7. 0 이하이면 지역을 나누지 않는다 (CandidateSelector)
 * @param areaMaxRadiusKm 지역을 못 만들 때 넓히는 최대 반경(km). 기본 10
 */
@ConfigurationProperties(prefix = "ai")
public record AiProperties(
        int dailyLimit,
        int timeoutSeconds,
        int retryLimit,
        int candidateLimit,
        int minCandidates,
        String baseUrl,
        String apiKey,
        String model,
        double areaRadiusKm,
        double areaMaxRadiusKm) {

    public boolean hasApiKey() {
        return apiKey != null && !apiKey.isBlank();
    }
}
