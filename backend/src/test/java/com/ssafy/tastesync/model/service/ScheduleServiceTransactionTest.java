package com.ssafy.tastesync.model.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.IllegalTransactionStateException;

/**
 * replaceDay 는 B 의 방장 확정 트랜잭션 안에서만 부를 수 있는지(MANDATORY) 확인한다.
 * 이 클래스는 트랜잭션 없이 돌므로 DB 에 쓰는 준비 코드를 두지 않는다.
 */
@SpringBootTest
@ActiveProfiles("test")
class ScheduleServiceTransactionTest {

    @Autowired
    private ScheduleService scheduleService;

    @Test
    void replaceDay_withoutTransaction_throws() {
        assertThatThrownBy(() -> scheduleService.replaceDay(-1L, -1L, List.of()))
                .isInstanceOf(IllegalTransactionStateException.class);
    }
}
