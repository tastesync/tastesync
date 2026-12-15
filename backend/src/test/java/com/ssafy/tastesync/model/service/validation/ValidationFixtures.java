package com.ssafy.tastesync.model.service.validation;

import java.math.BigDecimal;
import java.time.LocalTime;

import com.ssafy.tastesync.config.ValidationProperties;
import com.ssafy.tastesync.model.dto.response.ScheduleItem;

/** 검진 테스트용 항목 생성. 좌표 기본값은 제주시청 부근이다. */
final class ValidationFixtures {

    static final ValidationProperties PROPERTIES = new ValidationProperties(30, 12);
    static final double BASE_LAT = 33.4996;
    static final double BASE_LNG = 126.5312;

    private ValidationFixtures() {
    }

    /** 좌표가 같은 항목. visit 은 "HH:mm", null 가능. */
    static ScheduleItem item(int order, String visit, Integer stay) {
        return item(order, visit, stay, BASE_LAT, BASE_LNG);
    }

    static ScheduleItem item(int order, String visit, Integer stay, Double lat, Double lng) {
        return new ScheduleItem(null, order, null, "장소" + order, null,
                lat == null ? null : BigDecimal.valueOf(lat), lng == null ? null : BigDecimal.valueOf(lng),
                visit == null ? null : LocalTime.parse(visit), stay, null);
    }
}
