package com.ssafy.tastesync.model.service.tourapi;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.config.TourApiProperties;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 한국관광공사 KorService2 실제 호출 (설계 그림 3-17, 구현·운영 5.9). TOUR_API_KEY 가 있을 때만 뜬다.
 * <ul>
 *   <li>연결·응답 모두 timeoutSeconds(5) 제한. 넘거나, 인증키 오류·호출 한도(XML 응답), resultCode 가 0000 이 아니거나,
 *       JSON 형식이 틀리면 G003. detail 에는 원인만 담고 키·주소는 남기지 않는다.</li>
 *   <li>동기화 목록은 법정동 시도 코드(lDongRegnCd)로 조회한다. KorService2 는 areaCode 로 조회하면 일부만 온다
 *       (4일차 확인: 제주 areaCode=39 1,078건, lDongRegnCd=50 2,638건). 지역 판단은 응답의 areacode 를 그대로 쓴다.</li>
 *   <li>modifiedtime 파라미터는 "이후"가 아니라 앞자리 일치라서 쓰지 않는다. arrange=C(수정 시각 내림차순)로 받고
 *       modifiedSince 이전 건이 나오면 거기서 멈춘다 (7일차 안건 Q1).</li>
 *   <li>인코딩 키(%2B 등)를 넣어도 이중 인코딩되지 않게 한 번 풀어서 쓴다 (2일차 확인).</li>
 * </ul>
 */
@Slf4j
@Component
@ConditionalOnExpression("'${tour-api.service-key:}' != ''")
public class KtoTourApiClient implements TourApiClient {

    /**
     * 시도 코드(관광공사 지역 코드) → 법정동 시도 코드. 표에 없는 시도는 areaCode 로 조회한다.
     * 7일차에 17개 시도를 두 방식으로 조회해 건수가 많은 쪽을 골랐다 (7일차 테스트 결과 표).
     * - 세종은 36 이 아니라 36110 이다 (36 은 0건).
     * - 광주(5)·전남(38)은 법정동 코드 쪽이 적어서(87 대 224, 396 대 972) areaCode 로 조회한다.
     */
    static final Map<Integer, Integer> LDONG_REGN_CODES = Map.ofEntries(
            Map.entry(1, 11), Map.entry(2, 28), Map.entry(3, 30), Map.entry(4, 27),
            Map.entry(6, 26), Map.entry(7, 31), Map.entry(8, 36110), Map.entry(31, 41), Map.entry(32, 51),
            Map.entry(33, 43), Map.entry(34, 44), Map.entry(35, 47), Map.entry(36, 48), Map.entry(37, 52),
            Map.entry(39, 50));

    private static final DateTimeFormatter MODIFIED_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final TourApiProperties properties;
    private final JsonMapper jsonMapper;
    private final RestClient restClient;

    @Autowired
    public KtoTourApiClient(TourApiProperties properties, JsonMapper jsonMapper) {
        this(properties, jsonMapper, RestClient.builder().requestFactory(timeoutRequestFactory(properties)));
    }

    /** 테스트가 가짜 서버(MockRestServiceServer)를 묶은 builder 를 넘긴다. */
    KtoTourApiClient(TourApiProperties properties, JsonMapper jsonMapper, RestClient.Builder builder) {
        this.properties = properties;
        this.jsonMapper = jsonMapper;
        this.restClient = builder.build();
    }

    private static JdkClientHttpRequestFactory timeoutRequestFactory(TourApiProperties properties) {
        Duration timeout = Duration.ofSeconds(properties.timeoutSeconds());
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(timeout).build());
        requestFactory.setReadTimeout(timeout);
        return requestFactory;
    }

    @Override
    public TourApiPage fetchSyncList(Integer areaCode, LocalDateTime modifiedSince, int pageNo) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("numOfRows", properties.numOfRows());
        params.put("pageNo", pageNo);
        params.put("arrange", "C");
        Integer lDongRegnCd = LDONG_REGN_CODES.get(areaCode);
        if (lDongRegnCd != null) {
            params.put("lDongRegnCd", lDongRegnCd);
        } else {
            params.put("areaCode", areaCode);
        }
        JsonNode body = call("areaBasedSyncList2", params);

        List<TourApiItem> received = items(body).stream().map(this::toItem).toList();
        List<TourApiItem> changed = new ArrayList<>();
        boolean reachedOlder = false;
        for (TourApiItem item : received) {
            if (modifiedSince != null && item.modifiedTime() != null && !item.modifiedTime().isAfter(modifiedSince)) {
                reachedOlder = true;
                break;
            }
            changed.add(item);
        }
        int totalCount = body.path("totalCount").asInt(0);
        boolean hasMore = !received.isEmpty() && !reachedOlder && (long) pageNo * properties.numOfRows() < totalCount;
        return new TourApiPage(changed, pageNo, totalCount, hasMore);
    }

    @Override
    public String fetchOverview(Integer contentId) {
        if (contentId == null) {
            return null;
        }
        JsonNode body = call("detailCommon2", Map.of("contentId", contentId));
        List<JsonNode> items = items(body);
        return items.isEmpty() ? null : text(items.getFirst(), "overview");
    }

    /** 오퍼레이션을 부르고 response.body 를 돌려준다. 실패는 모두 G003. */
    private JsonNode call(String operation, Map<String, Object> params) {
        String raw;
        try {
            raw = restClient.get().uri(uri(operation, params)).retrieve().body(String.class);
        } catch (RestClientException e) {
            // 연결 실패, 5초 초과, 4xx(잘못된 키는 403), 5xx
            log.warn("관광공사 API 호출 실패: {} {}", operation, e.getClass().getSimpleName());
            throw new BusinessException(ResCode.G003, operation + " 호출 실패 (" + e.getClass().getSimpleName() + ")");
        }
        String text = raw == null ? "" : raw.strip();
        if (text.startsWith("<")) {
            // 인증키 오류(30)·호출 한도 초과(22)는 _type=json 이어도 XML 로 온다.
            String reason = between(text, "<returnReasonCode>", "</returnReasonCode>");
            log.warn("관광공사 API 오류 응답: {} reasonCode={}", operation, reason);
            throw new BusinessException(ResCode.G003, operation + " 오류 응답 (reasonCode " + reason + ")");
        }
        JsonNode root;
        try {
            root = jsonMapper.readTree(text);
        } catch (JacksonException e) {
            log.warn("관광공사 API 응답 형식 오류: {}", operation);
            throw new BusinessException(ResCode.G003, operation + " 응답 형식 오류");
        }
        JsonNode response = root.path("response");
        String resultCode = response.path("header").path("resultCode").asString("");
        if (!"0000".equals(resultCode)) {
            String message = response.path("header").path("resultMsg").asString("");
            log.warn("관광공사 API 결과 오류: {} {} {}", operation, resultCode, message);
            throw new BusinessException(ResCode.G003, operation + " 결과 오류 (" + resultCode + " " + message + ")");
        }
        return response.path("body");
    }

    /** 공통 파라미터를 붙인다. 키의 + / = 가 그대로 가면 깨지므로 값마다 직접 인코딩한다. */
    private URI uri(String operation, Map<String, Object> params) {
        Map<String, Object> query = new LinkedHashMap<>();
        query.put("serviceKey", decodedKey());
        query.put("MobileOS", "ETC");
        query.put("MobileApp", properties.mobileApp());
        query.put("_type", "json");
        query.putAll(params);
        String queryString = query.entrySet().stream()
                .map(entry -> entry.getKey() + "=" + URLEncoder.encode(String.valueOf(entry.getValue()), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
        return URI.create(properties.baseUrl() + "/" + operation + "?" + queryString);
    }

    private String decodedKey() {
        String key = properties.serviceKey().strip();
        return key.contains("%") ? URLDecoder.decode(key, StandardCharsets.UTF_8) : key;
    }

    /** body.items 가 빈 문자열("")이거나 item 이 객체 하나로 오는 경우를 모두 목록으로 맞춘다. */
    private static List<JsonNode> items(JsonNode body) {
        JsonNode item = body.path("items").path("item");
        List<JsonNode> list = new ArrayList<>();
        if (item.isArray()) {
            item.forEach(list::add);
        } else if (item.isObject()) {
            list.add(item);
        }
        return list;
    }

    private TourApiItem toItem(JsonNode node) {
        String addr1 = text(node, "addr1");
        String addr2 = text(node, "addr2");
        String address = addr1 == null ? addr2 : (addr2 == null ? addr1 : addr1 + " " + addr2);
        return new TourApiItem(
                integer(node, "contentid"),
                integer(node, "contenttypeid"),
                text(node, "title"),
                address,
                coordinate(node, "mapy"),
                coordinate(node, "mapx"),
                text(node, "firstimage"),
                integer(node, "areacode"),
                integer(node, "sigungucode"),
                text(node, "lclsSystm1"),
                text(node, "lclsSystm2"),
                text(node, "lclsSystm3"),
                !"0".equals(text(node, "showflag")),
                modifiedTime(text(node, "modifiedtime")));
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (value.isMissingNode() || value.isNull()) {
            return null;
        }
        String text = value.asString("").strip();
        return text.isEmpty() ? null : text;
    }

    private static Integer integer(JsonNode node, String field) {
        String text = text(node, field);
        try {
            return text == null ? null : Integer.valueOf(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 좌표는 문자열로 오고, 없으면 "" 또는 "0" 이다. */
    private static BigDecimal coordinate(JsonNode node, String field) {
        String text = text(node, field);
        try {
            BigDecimal value = text == null ? null : new BigDecimal(text);
            return value == null || value.signum() == 0 ? null : value;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static LocalDateTime modifiedTime(String text) {
        try {
            return text == null ? null : LocalDateTime.parse(text, MODIFIED_TIME);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static String between(String text, String start, String end) {
        int from = text.indexOf(start);
        int to = from < 0 ? -1 : text.indexOf(end, from);
        return from < 0 || to < 0 ? "?" : text.substring(from + start.length(), to);
    }
}
