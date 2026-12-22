package com.ssafy.tastesync.model.service.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.config.AiProperties;
import com.ssafy.tastesync.model.dto.enums.InterestTag;
import com.ssafy.tastesync.model.service.ai.dto.AiPlanInput;
import com.ssafy.tastesync.model.service.ai.dto.Region;
import com.ssafy.tastesync.model.service.ai.dto.AiPlanResult;
import com.ssafy.tastesync.model.service.ai.dto.AnonymousPreference;
import com.ssafy.tastesync.model.service.ai.dto.Candidate;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class ExternalAiGatewayTest {

    private static final String URL = "https://gms.example/v1/responses";
    private static final String KEY = "test-key";
    private static final String MODEL_JSON = "{\\\"options\\\":[{\\\"title\\\":\\\"바다\\\",\\\"reason\\\":\\\"이유\\\","
            + "\\\"items\\\":[{\\\"attractionNo\\\":101,\\\"visitTime\\\":\\\"09:00\\\",\\\"stayMinutes\\\":60}]}]}";

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private MockRestServiceServer server;
    private ExternalAiGateway gateway;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        gateway = new ExternalAiGateway(new AiProperties(20, 30, 1, 30, 5, URL, KEY, "gpt-6-luna", 0, 0), jsonMapper, builder);
    }

    @Test
    void generate_responsesApiOutputText_parsed() {
        server.expect(requestTo(URL)).andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer " + KEY))
                .andRespond(withSuccess("{\"output_text\":\"" + MODEL_JSON + "\"}", MediaType.APPLICATION_JSON));

        AiPlanResult result = gateway.generate(AiTestData.input(5));

        assertThat(result.options()).hasSize(1);
        assertThat(result.options().getFirst().items().getFirst().attractionNo()).isEqualTo(101L);
        server.verify();
    }

    @Test
    void generate_responsesApiOutputContent_parsed() {
        String body = "{\"output\":[{\"type\":\"message\",\"content\":[{\"type\":\"output_text\",\"text\":\""
                + MODEL_JSON + "\"}]}]}";
        server.expect(requestTo(URL)).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        assertThat(gateway.generate(AiTestData.input(5)).options().getFirst().title()).isEqualTo("바다");
    }

    @Test
    void generate_requestHasOnlyCandidatesAndPreferences() {
        server.expect(requestTo(URL))
                .andExpect(request -> {
                    String sent = ((MockClientHttpRequest) request).getBodyAsString();
                    assertThat(sent).contains("\"model\":\"gpt-6-luna\"", "장소101", "SEA");
                    assertThat(sent).doesNotContain("mno", "email", "이메일");
                })
                .andRespond(withSuccess("{\"output_text\":\"" + MODEL_JSON + "\"}", MediaType.APPLICATION_JSON));

        gateway.generate(AiTestData.input(5));
        server.verify();
    }

    @Test
    void generate_responsesApi_sendsStrictSchema() {
        server.expect(requestTo(URL)).andExpect(request -> {
            JsonNode format = jsonMapper.readTree(((MockClientHttpRequest) request).getBodyAsString())
                    .path("text").path("format");
            assertThat(format.path("type").asString()).isEqualTo("json_schema");
            assertStrictSchema(format);
        }).andRespond(withSuccess("{\"output_text\":\"" + MODEL_JSON + "\"}", MediaType.APPLICATION_JSON));

        gateway.generate(AiTestData.input(5));
        server.verify();
    }

    @Test
    void generate_chatCompletions_sendsStrictSchema() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer chatServer = MockRestServiceServer.bindTo(builder).build();
        ExternalAiGateway chatGateway = new ExternalAiGateway(new AiProperties(20, 30, 1, 30, 5,
                "https://gms.example/v1", KEY, "gpt-6-luna", 0, 0), jsonMapper, builder);
        chatServer.expect(requestTo("https://gms.example/v1/chat/completions")).andExpect(request -> {
            JsonNode format = jsonMapper.readTree(((MockClientHttpRequest) request).getBodyAsString())
                    .path("response_format");
            assertThat(format.path("type").asString()).isEqualTo("json_schema");
            assertStrictSchema(format.path("json_schema"));
        }).andRespond(withSuccess("{\"choices\":[{\"message\":{\"content\":\"" + MODEL_JSON + "\"}}]}",
                MediaType.APPLICATION_JSON));

        chatGateway.generate(AiTestData.input(5));
        chatServer.verify();
    }

    /** 대안 2개, 장소 4~6곳, 후보 번호만. */
    private static void assertStrictSchema(JsonNode format) {
        assertThat(format.path("strict").asBoolean()).isTrue();
        JsonNode options = format.path("schema").path("properties").path("options");
        assertThat(options.path("minItems").asInt()).isEqualTo(2);
        assertThat(options.path("maxItems").asInt()).isEqualTo(2);
        JsonNode items = options.path("items").path("properties").path("items");
        assertThat(items.path("minItems").asInt()).isEqualTo(4);
        assertThat(items.path("maxItems").asInt()).isEqualTo(6);
        assertThat(items.path("items").path("properties").path("attractionNo").path("enum").size()).isEqualTo(5);
    }

    @Test
    void prompt_restaurantAndCafe_countsMealPlacesWithoutTimes() {
        String prompt = gateway.prompt(inputWithTags(InterestTag.RESTAURANT, InterestTag.CAFE, InterestTag.SEA));

        assertThat(prompt).contains("맛집(RESTAURANT) 장소를 대안마다 1곳", "맛집을 2곳 넣는다 (점심·저녁)",
                "카페(CAFE)는 대안마다 최대 2곳");
        assertThat(prompt).doesNotContain("11:30", "17:30", "14:00", "연달아");
    }

    @Test
    void prompt_cafeOnly_cafeInsteadOfLunch() {
        String prompt = gateway.prompt(inputWithTags(InterestTag.CAFE, InterestTag.SEA));

        assertThat(prompt).contains("카페(CAFE) 장소를 대안마다 1곳 넣는다 (점심 대신)", "최대 2곳");
        assertThat(prompt).doesNotContain("맛집(RESTAURANT) 장소를");
    }

    @Test
    void prompt_noRestaurantOrCafe_noMealRules() {
        String prompt = gateway.prompt(inputWithTags(InterestTag.SEA, InterestTag.NATURE));

        assertThat(prompt).doesNotContain("점심", "맛집(RESTAURANT) 장소를", "카페(CAFE) 장소를");
    }

    @Test
    void prompt_selectsPlacesOnly_noTimeCalculation() {
        String prompt = gateway.prompt(AiTestData.input(5));

        assertThat(prompt).contains("장소만 고른다", "참여자1, 참여자2", "최소 1곳씩", "참여자마다 어떤 장소",
                "순서 표현은 쓰지 않는다");
        assertThat(prompt).doesNotContain("시속", "HH:mm", "visitTime", "09:00");
    }

    @Test
    void prompt_withRegions_eachOptionUsesItsRegion() {
        AiPlanInput input = new AiPlanInput(AiTestData.candidates(5), List.of(),
                List.of(new Region("A", 3), new Region("B", 2)));

        assertThat(gateway.prompt(input)).contains("한 대안의 장소는 모두 한 지역에서",
                "options[0] 은 region A 후보만", "options[1] 은 region B 후보만");
        assertThat(gateway.prompt(AiTestData.input(5))).doesNotContain("region(지역)");
    }

    @Test
    void prompt_withStartName_nameOnlyInInputJson() {
        AiPlanInput input = new AiPlanInput(AiTestData.candidates(5), List.of(), List.of(), "애월 숙소");

        String prompt = gateway.prompt(input);

        assertThat(prompt).contains("출발지(입력의 startName) 근처", "\"startName\":\"애월 숙소\"",
                "같은 장소를 2곳 넘게 함께 쓰지 않는다");
        assertThat(gateway.prompt(AiTestData.input(5))).doesNotContain("출발지(입력의 startName)");
    }

    @Test
    void prompt_withRegions_noOverlapRule() {
        AiPlanInput input = new AiPlanInput(AiTestData.candidates(5), List.of(),
                List.of(new Region("A", 3), new Region("B", 2)));

        assertThat(gateway.prompt(input)).doesNotContain("같은 장소를 2곳 넘게");
    }

    @Test
    void prompt_restaurantInOneRegionOnly_noRestaurantRule() {
        // 맛집이 지역 A 에만 있으면 대안 2가 맛집 규칙을 지킬 수 없으므로 규칙을 넣지 않는다
        List<Candidate> candidates = List.of(
                tagged(101, InterestTag.RESTAURANT, "A"), tagged(102, InterestTag.SEA, "A"),
                tagged(103, InterestTag.SEA, "B"), tagged(104, InterestTag.SEA, "B"));
        AiPlanInput input = new AiPlanInput(candidates, List.of(), List.of(new Region("A", 2), new Region("B", 2)));

        assertThat(gateway.prompt(input)).doesNotContain("맛집(RESTAURANT) 장소를 대안마다");
    }

    @Test
    void prompt_restaurantInEveryRegion_hasRestaurantRule() {
        List<Candidate> candidates = List.of(
                tagged(101, InterestTag.RESTAURANT, "A"), tagged(102, InterestTag.SEA, "A"),
                tagged(103, InterestTag.RESTAURANT, "B"), tagged(104, InterestTag.SEA, "B"));
        AiPlanInput input = new AiPlanInput(candidates, List.of(), List.of(new Region("A", 2), new Region("B", 2)));

        assertThat(gateway.prompt(input)).contains("맛집(RESTAURANT) 장소를 대안마다 1곳");
    }

    private static Candidate tagged(long no, InterestTag tag, String region) {
        return new Candidate(no, "장소" + no, List.of(tag), 60, 5000,
                new BigDecimal("33.4996"), new BigDecimal("126.5312"), region);
    }

    @Test
    void generate_brokenJson_I002() {
        server.expect(requestTo(URL)).andRespond(withSuccess("{\"output_text\":\"일정입니다 {\"}", MediaType.APPLICATION_JSON));

        assertResCode(ResCode.I002);
    }

    @Test
    void generate_noModelOutput_I002() {
        server.expect(requestTo(URL)).andRespond(withSuccess("{\"output\":[]}", MediaType.APPLICATION_JSON));

        assertResCode(ResCode.I002);
    }

    @Test
    void generate_serverError_I001() {
        server.expect(requestTo(URL)).andRespond(withServerError());

        assertResCode(ResCode.I001);
    }

    @Test
    void generate_timeout_I003() {
        server.expect(requestTo(URL)).andRespond(withException(new SocketTimeoutException("read timed out")));

        assertResCode(ResCode.I003);
    }

    private void assertResCode(ResCode expected) {
        assertThatThrownBy(() -> gateway.generate(AiTestData.input(5)))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getResCode()).isEqualTo(expected))
                .satisfies(e -> assertThat(e.getMessage()).doesNotContain(KEY));
    }

    /** 태그마다 후보 한 곳 (번호 101 부터). 참여자는 SEA 한 명. */
    private static AiPlanInput inputWithTags(InterestTag... tags) {
        List<Candidate> candidates = new ArrayList<>();
        for (InterestTag tag : tags) {
            long no = 101 + candidates.size();
            candidates.add(new Candidate(no, "장소" + no, List.of(tag), 60, 5000,
                    new BigDecimal("33.4996"), new BigDecimal("126.5312")));
        }
        return new AiPlanInput(candidates, List.of(new AnonymousPreference(List.of(InterestTag.SEA))));
    }
}
