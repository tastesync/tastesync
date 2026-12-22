package com.ssafy.tastesync.model.service.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.config.AiProperties;

class AiCallLimiterTest {

    private final AiCallLimiter limiter = new AiCallLimiter(new AiProperties(20, 30, 1, 30, 5, null, null, null, 0, 0));

    @Test
    void acquire_upToDailyLimit_ok_thenI005() {
        for (int i = 0; i < 20; i++) {
            limiter.acquire(1L);
        }

        assertThatThrownBy(() -> limiter.acquire(1L))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getResCode()).isEqualTo(ResCode.I005));
    }

    @Test
    void acquire_countsPerMember() {
        for (int i = 0; i < 20; i++) {
            limiter.acquire(1L);
        }

        assertThatCode(() -> limiter.acquire(2L)).doesNotThrowAnyException();
    }
}
