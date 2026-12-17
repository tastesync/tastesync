package com.ssafy.tastesync.model.service.tourapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.hamcrest.Matchers.startsWith;

import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.config.TourApiProperties;

import tools.jackson.databind.json.JsonMapper;

/** 관광공사 응답 변환과 오류 처리 (2일차 응답 메모 4절, 7일차 안건 Q1·Q2). 실제 API 는 부르지 않는다. */
class KtoTourApiClientTest {

    private static final String BASE = "https://tour.example/KorService2";
    /** 디코딩 키에 + / = 가 섞인 경우 */
    private static final String KEY = "ab+c/d==";

    private MockRestServiceServer server;
    private KtoTourApiClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new KtoTourApiClient(new TourApiProperties(BASE, KEY, "tastesync", 2, 5, List.of(39)),
                JsonMapper.builder().build(), builder);
    }

    private static String item(String contentId, String modified, String areacode, String showflag) {
        return """
                {"contentid":"%s","contenttypeid":"12","title":"장소%s","addr1":"제주시","addr2":"1번지",
                 "areacode":"%s","sigungucode":"%s","mapx":"126.5","mapy":"33.4","firstimage":"",
                 "lclsSystm1":"NA","lclsSystm2":"NA02","lclsSystm3":"NA020900","showflag":"%s","modifiedtime":"%s"}"""
                .formatted(contentId, contentId, areacode, areacode.isEmpty() ? "" : "4", showflag, modified);
    }

    private static String page(int totalCount, String items) {
        return """
                {"response":{"header":{"resultCode":"0000","resultMsg":"OK"},
                 "body":{"items":%s,"numOfRows":2,"pageNo":1,"totalCount":%d}}}""".formatted(items, totalCount);
    }

    @Test
    void fetchSyncList_queriesByLegalDongCodeSortedByModifiedTime_andEncodesKey() {
        server.expect(requestTo(startsWith(BASE + "/areaBasedSyncList2?serviceKey=ab%2Bc%2Fd%3D%3D")))
                .andExpect(queryParam("lDongRegnCd", "50"))
                .andExpect(queryParam("arrange", "C"))
                .andExpect(queryParam("_type", "json"))
                .andRespond(withSuccess(page(0, "\"\""), MediaType.APPLICATION_JSON));

        TourApiPage result = client.fetchSyncList(39, null, 1);

        assertThat(result.items()).isEmpty();
        assertThat(result.hasMore()).isFalse();
        server.verify();
    }

    @Test
    void fetchSyncList_convertsFields() {
        String items = "{\"item\":[" + item("101", "20261216100000", "39", "1") + ","
                + item("102", "20261215100000", "", "0") + "]}";
        server.expect(requestTo(startsWith(BASE))).andRespond(withSuccess(page(5, items), MediaType.APPLICATION_JSON));

        TourApiPage result = client.fetchSyncList(39, null, 1);

        TourApiItem first = result.items().getFirst();
        assertThat(first.contentId()).isEqualTo(101);
        assertThat(first.contentTypeId()).isEqualTo(12);
        assertThat(first.address()).isEqualTo("제주시 1번지");
        assertThat(first.latitude()).isEqualByComparingTo(new BigDecimal("33.4"));
        assertThat(first.longitude()).isEqualByComparingTo(new BigDecimal("126.5"));
        assertThat(first.firstImage()).isNull();
        assertThat(first.areaCode()).isEqualTo(39);
        assertThat(first.sigunguCode()).isEqualTo(4);
        assertThat(first.lclsSystm3()).isEqualTo("NA020900");
        assertThat(first.showFlag()).isTrue();
        assertThat(first.modifiedTime()).isEqualTo(LocalDateTime.of(2026, 12, 16, 10, 0));
        TourApiItem second = result.items().get(1);
        assertThat(second.areaCode()).isNull();
        assertThat(second.sigunguCode()).isNull();
        assertThat(second.showFlag()).isFalse();
        // 2건 × 1페이지 < 전체 5건
        assertThat(result.hasMore()).isTrue();
    }

    @Test
    void fetchSyncList_stopsAtItemsNotAfterSince() {
        String items = "{\"item\":[" + item("101", "20261216100000", "39", "1") + ","
                + item("102", "20261210090000", "39", "1") + "]}";
        server.expect(requestTo(startsWith(BASE))).andRespond(withSuccess(page(500, items), MediaType.APPLICATION_JSON));

        TourApiPage result = client.fetchSyncList(39, LocalDateTime.of(2026, 12, 10, 9, 0), 1);

        assertThat(result.items()).extracting(TourApiItem::contentId).containsExactly(101);
        assertThat(result.hasMore()).isFalse();
    }

    @Test
    void fetchSyncList_singleItemObject_isList() {
        String items = "{\"item\":" + item("101", "20261216100000", "39", "1") + "}";
        server.expect(requestTo(startsWith(BASE))).andRespond(withSuccess(page(1, items), MediaType.APPLICATION_JSON));

        assertThat(client.fetchSyncList(39, null, 1).items()).hasSize(1);
    }

    @Test
    void fetchSyncList_unknownSido_queriesByAreaCode() {
        server.expect(requestTo(startsWith(BASE))).andExpect(queryParam("areaCode", "99"))
                .andRespond(withSuccess(page(0, "\"\""), MediaType.APPLICATION_JSON));

        client.fetchSyncList(99, null, 1);
        server.verify();
    }

    @Test
    void xmlErrorResponse_isG003_withoutKey() {
        String xml = "<OpenAPI_ServiceResponse><cmmMsgHeader><returnReasonCode>30</returnReasonCode>"
                + "</cmmMsgHeader></OpenAPI_ServiceResponse>";
        server.expect(requestTo(startsWith(BASE))).andRespond(withSuccess(xml, MediaType.TEXT_XML));

        assertThatThrownBy(() -> client.fetchSyncList(39, null, 1))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getResCode()).isEqualTo(ResCode.G003);
                    assertThat(e.getDetail().toString()).contains("30").doesNotContain(KEY);
                });
    }

    @Test
    void resultCodeError_isG003() {
        String body = "{\"response\":{\"header\":{\"resultCode\":\"10\",\"resultMsg\":\"INVALID_REQUEST\"}}}";
        server.expect(requestTo(startsWith(BASE))).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.fetchSyncList(39, null, 1))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getResCode()).isEqualTo(ResCode.G003));
    }

    @Test
    void forbiddenOrTimeoutOrBrokenJson_isG003() {
        server.expect(requestTo(startsWith(BASE))).andRespond(withStatus(HttpStatus.FORBIDDEN));
        server.expect(requestTo(startsWith(BASE))).andRespond(withException(new SocketTimeoutException("timeout")));
        server.expect(requestTo(startsWith(BASE))).andRespond(withSuccess("{broken", MediaType.APPLICATION_JSON));

        for (int i = 0; i < 3; i++) {
            assertThatThrownBy(() -> client.fetchSyncList(39, null, 1))
                    .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getResCode()).isEqualTo(ResCode.G003));
        }
    }

    @Test
    void fetchOverview_readsFirstItem() {
        String items = "{\"item\":[{\"contentid\":\"101\",\"overview\":\"바다가 보이는 길\"}]}";
        server.expect(requestTo(startsWith(BASE + "/detailCommon2"))).andExpect(queryParam("contentId", "101"))
                .andRespond(withSuccess(page(1, items), MediaType.APPLICATION_JSON));

        assertThat(client.fetchOverview(101)).isEqualTo("바다가 보이는 길");
        assertThat(client.fetchOverview(null)).isNull();
    }
}
