package com.ssafy.tastesync.model.service.ai;

import java.net.SocketTimeoutException;
import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.config.AiProperties;
import com.ssafy.tastesync.model.dto.enums.InterestTag;
import com.ssafy.tastesync.model.service.ai.dto.AiPlanInput;
import com.ssafy.tastesync.model.service.ai.dto.AiPlanResult;
import com.ssafy.tastesync.model.service.ai.dto.Candidate;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 실제 AI 공급자(SSAFY GMS) 호출 (설계 그림 3-21, 명세 F08 3번). AI 키가 있을 때만 뜬다.
 * <ul>
 *   <li>AI_BASE_URL 이 /responses 로 끝나면 OpenAI Responses API, 아니면 {AI_BASE_URL}/chat/completions 로 보낸다
 *       (3일차 GMS 시험. GMS 는 Responses API).</li>
 *   <li>timeoutSeconds(30)를 넘으면 I003, 연결 실패·4xx·5xx 는 I001, 응답 형식 오류는 I002.</li>
 *   <li>보내는 값은 AiPlanInput(후보, 참여자별 관심 분야)뿐이다. 키와 응답 원문은 로그·예외에 남기지 않는다.</li>
 *   <li>프롬프트는 문서에 없어 3일차 시험 프롬프트를 쓴다 (5일차 안건 N6).</li>
 * </ul>
 */
@Slf4j
@Component
@ConditionalOnExpression("'${ai.api-key:}' != ''")
public class ExternalAiGateway implements AiGateway {

    private static final String SYSTEM = "너는 여행 일정 추천기다. 반드시 JSON 객체 하나만 출력한다. "
            + "설명 문장, 코드 블록 표시는 쓰지 않는다.";
    private static final String FORMAT = """
            {
              "options": [
                {
                  "title": "대안 제목 (한국어, 20자 이내)",
                  "reason": "추천 이유 (한국어 4문장 이내, 참여자마다 맞는 장소를 언급)",
                  "items": [
                    {"attractionNo": 후보 번호(숫자), "visitTime": "HH:mm", "stayMinutes": 숫자}
                  ]
                }
              ]
            }""";

    private final AiProperties properties;
    private final JsonMapper jsonMapper;
    private final RestClient restClient;

    @Autowired
    public ExternalAiGateway(AiProperties properties, JsonMapper jsonMapper) {
        this(properties, jsonMapper, RestClient.builder().requestFactory(timeoutRequestFactory(properties)));
    }

    /** 테스트가 가짜 서버(MockRestServiceServer)를 묶은 builder 를 넘긴다. */
    ExternalAiGateway(AiProperties properties, JsonMapper jsonMapper, RestClient.Builder builder) {
        this.properties = properties;
        this.jsonMapper = jsonMapper;
        this.restClient = builder.build();
    }

    /** 연결과 응답 대기 모두 timeoutSeconds(30) 제한. */
    private static JdkClientHttpRequestFactory timeoutRequestFactory(AiProperties properties) {
        Duration timeout = Duration.ofSeconds(properties.timeoutSeconds());
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(timeout).build());
        requestFactory.setReadTimeout(timeout);
        return requestFactory;
    }

    @Override
    public AiPlanResult generate(AiPlanInput input) {
        String body;
        try {
            body = restClient.post()
                    .uri(endpoint())
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("Authorization", "Bearer " + properties.apiKey())
                    .body(jsonMapper.writeValueAsString(requestBody(input)))
                    .retrieve()
                    .body(String.class);
        } catch (ResourceAccessException e) {
            if (isTimeout(e)) {
                log.warn("AI 응답 시간 초과 ({}초)", properties.timeoutSeconds());
                throw new BusinessException(ResCode.I003);
            }
            log.warn("AI 연결 실패: {}", e.getClass().getSimpleName());
            throw new BusinessException(ResCode.I001);
        } catch (RestClientException e) {
            log.warn("AI 공급자 오류: {}", e.getClass().getSimpleName());
            throw new BusinessException(ResCode.I001);
        }
        return parse(body);
    }

    /** 응답 본문에서 모델이 쓴 JSON 을 꺼내 AiPlanResult 로 바꾼다. 형식이 틀리면 I002. */
    private AiPlanResult parse(String body) {
        try {
            String text = extractText(jsonMapper.readTree(body == null ? "" : body));
            AiPlanResult result = jsonMapper.readValue(text, AiPlanResult.class);
            if (result == null || result.options() == null) {
                throw new BusinessException(ResCode.I002);
            }
            return result;
        } catch (JacksonException | IllegalArgumentException e) {
            log.warn("AI 응답 형식 오류: {}", e.getClass().getSimpleName());
            throw new BusinessException(ResCode.I002);
        }
    }

    private String endpoint() {
        String base = properties.baseUrl().replaceAll("/+$", "");
        return base.endsWith("/responses") ? base : base + "/chat/completions";
    }

    private Map<String, Object> requestBody(AiPlanInput input) {
        List<Map<String, String>> messages = List.of(
                Map.of("role", "system", "content", SYSTEM),
                Map.of("role", "user", "content", prompt(input)));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", properties.model());
        if (endpoint().endsWith("/responses")) {
            body.put("input", messages);
            body.put("text", Map.of("format", Map.of("type", "json_object")));
        } else {
            body.put("messages", messages);
            body.put("response_format", Map.of("type", "json_object"));
        }
        return body;
    }

    /**
     * 프롬프트. 식사 규칙은 후보에 맛집(RESTAURANT)·카페(CAFE)가 있을 때만 넣는다 (없는 장소를 요구하면 형식 오류가 난다).
     * preferences 는 이름 없이 보내므로 순서대로 "참여자1, 참여자2" 로 부르게 한다.
     */
    String prompt(AiPlanInput input) {
        String tagNames = Arrays.stream(InterestTag.values())
                .map(tag -> tag.name() + "=" + tag.getLabel())
                .collect(Collectors.joining(", "));
        return "하루 여행 일정 대안 2개를 JSON 으로 만든다.\n"
                + "규칙:\n"
                + "- options 는 정확히 2개. 대안마다 items 4~6곳.\n"
                + "- attractionNo 는 candidates 에 있는 번호만 쓴다. 한 대안 안에서 같은 장소를 두 번 쓰지 않는다.\n"
                + "- visitTime 은 HH:mm, 방문 순서대로 늘어난다. 앞 일정이 끝난 뒤 다음 장소까지 시속 30km 로 이동할 시간을 둔다.\n"
                + "- stayMinutes 는 후보의 stayMinutes 를 기본으로 쓴다. 하루 체류 시간 합은 12시간 이하.\n"
                + "- 첫 장소는 09:00~10:00 사이에 시작한다.\n"
                + mealRules(input.candidates())
                + "- 야경(NIGHT_VIEW) 장소는 저녁 시간에 둔다.\n"
                + "- latitude·longitude 를 보고 가까운 장소끼리 묶어, 이동 거리가 짧은 순서로 둔다. 먼 곳을 오가지 않는다.\n"
                + "- preferences 는 참여자별 관심 분야다. 순서대로 참여자1, 참여자2 … 로 부른다.\n"
                + "- 대안마다 참여자 한 명 한 명에게 그 사람 관심 분야 태그를 가진 장소가 최소 1곳씩 있어야 한다.\n"
                + "- reason 에는 참여자마다 어떤 장소가 그 사람 취향에 맞는지 언급한다.\n"
                + "- 두 대안은 서로 다른 성격이어야 한다.\n"
                + "- 추천 이유에는 태그 코드 대신 한국어 이름을 쓴다 (" + tagNames + ").\n\n"
                + "입력 (AiPlanInput):\n" + jsonMapper.writeValueAsString(input)
                + "\n\n출력 형식 (AiPlanResult):\n" + FORMAT;
    }

    /** 후보에 있는 식당·카페에 맞춰 식사 시간 규칙을 만든다. 둘 다 없으면 빈 문자열. */
    private static String mealRules(List<Candidate> candidates) {
        boolean hasRestaurant = candidates.stream().anyMatch(c -> c.interestTags().contains(InterestTag.RESTAURANT));
        boolean hasCafe = candidates.stream().anyMatch(c -> c.interestTags().contains(InterestTag.CAFE));
        if (!hasRestaurant && !hasCafe) {
            return "";
        }
        StringBuilder rules = new StringBuilder();
        rules.append(hasRestaurant
                ? "- 점심: 11:30~13:30 사이에 맛집(RESTAURANT) 장소 1곳을 반드시 둔다.\n"
                : "- 점심: 11:30~13:30 사이에 카페(CAFE) 장소 1곳을 반드시 둔다.\n");
        if (hasRestaurant) {
            rules.append("- 저녁: 일정이 18:00 를 넘으면 17:30~19:30 사이에 맛집(RESTAURANT) 장소 1곳을 반드시 둔다.\n");
        }
        if (hasCafe) {
            rules.append("- 카페(CAFE)는 하루 최대 2곳, 14:00~16:00 사이를 권장한다.\n");
        }
        rules.append("- 맛집(RESTAURANT)·카페(CAFE) 장소를 연달아 두지 않는다. 사이에 다른 장소를 하나 이상 둔다.\n");
        return rules.toString();
    }

    /** Responses API(output_text 또는 output[].content[].text)와 chat/completions 응답에서 모델 출력 글을 꺼낸다. */
    private static String extractText(JsonNode root) {
        JsonNode choices = root.path("choices");
        if (choices.isArray() && choices.size() > 0) {
            return choices.get(0).path("message").path("content").asString();
        }
        if (root.path("output_text").isString()) {
            return root.path("output_text").asString();
        }
        StringBuilder text = new StringBuilder();
        for (JsonNode output : root.path("output").values()) {
            for (JsonNode content : output.path("content").values()) {
                String type = content.path("type").asString("");
                if (type.equals("output_text") || type.equals("text")) {
                    text.append(content.path("text").asString(""));
                }
            }
        }
        if (text.isEmpty()) {
            throw new IllegalArgumentException("모델 출력 없음");
        }
        return text.toString();
    }

    private static boolean isTimeout(Throwable e) {
        for (Throwable cause = e; cause != null; cause = cause.getCause()) {
            if (cause instanceof SocketTimeoutException || cause instanceof HttpTimeoutException) {
                return true;
            }
        }
        return false;
    }
}
