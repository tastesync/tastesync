package com.ssafy.tastesync.model.service.route;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.ExpectedCount.twice;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.ssafy.tastesync.config.RouteProperties;

import tools.jackson.databind.json.JsonMapper;

class KakaoRouteGatewayTest {

    private static final String BASE = "https://navi.example";
    private static final String KEY = "test-rest-key";
    private static final BigDecimal LAT1 = new BigDecimal("33.4996");
    private static final BigDecimal LNG1 = new BigDecimal("126.5312");
    private static final BigDecimal LAT2 = new BigDecimal("33.2541");
    private static final BigDecimal LNG2 = new BigDecimal("126.5600");

    private MockRestServiceServer server;
    private KakaoRouteGateway gateway;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        gateway = new KakaoRouteGateway(new RouteProperties(BASE, KEY, 3, 100), JsonMapper.builder().build(), builder);
    }

    @Test
    void driveSeconds_success_readsDurationAndSendsLngLat() {
        // 쉼표는 %2C 로 인코딩돼 나간다 (카카오는 그대로 받는다)
        server.expect(once(), requestTo(containsString("/v1/directions?origin=126.531200%2C33.499600"
                        + "&destination=126.560000%2C33.254100&summary=true")))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "KakaoAK " + KEY))
                .andRespond(withSuccess(route(0, 4320), MediaType.APPLICATION_JSON));

        assertThat(gateway.driveSeconds(LAT1, LNG1, LAT2, LNG2)).isEqualTo(4320);
        // 같은 구간은 캐시에서 읽는다 (요청 1번)
        assertThat(gateway.driveSeconds(LAT1, LNG1, LAT2, LNG2)).isEqualTo(4320);
        server.verify();
    }

    @Test
    void driveSeconds_noRoad_nullAndCached() {
        server.expect(once(), requestTo(containsString("/v1/directions")))
                .andRespond(withSuccess(route(103, 0), MediaType.APPLICATION_JSON));

        assertThat(gateway.driveSeconds(LAT1, LNG1, LAT2, LNG2)).isNull();
        assertThat(gateway.driveSeconds(LAT1, LNG1, LAT2, LNG2)).isNull();
        server.verify();
    }

    @Test
    void driveSeconds_within5m_zero() {
        server.expect(requestTo(containsString("/v1/directions")))
                .andRespond(withSuccess(route(104, 0), MediaType.APPLICATION_JSON));

        assertThat(gateway.driveSeconds(LAT1, LNG1, LAT1, LNG1)).isZero();
    }

    @Test
    void driveSeconds_serverError_nullAndNotCached() {
        server.expect(twice(), requestTo(containsString("/v1/directions"))).andRespond(withServerError());

        assertThat(gateway.driveSeconds(LAT1, LNG1, LAT2, LNG2)).isNull();
        assertThat(gateway.driveSeconds(LAT1, LNG1, LAT2, LNG2)).isNull();
        server.verify();
    }

    private static String route(int resultCode, int durationSeconds) {
        String summary = resultCode == 0 ? ",\"summary\":{\"distance\":53700,\"duration\":" + durationSeconds + "}" : "";
        return "{\"trans_id\":\"t\",\"routes\":[{\"result_code\":" + resultCode + ",\"result_msg\":\"m\"" + summary + "}]}";
    }
}
