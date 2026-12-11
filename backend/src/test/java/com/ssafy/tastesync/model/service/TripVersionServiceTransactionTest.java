package com.ssafy.tastesync.model.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.IllegalTransactionStateException;

/**
 * advance 는 호출한 쪽 트랜잭션 안에서만 부를 수 있는지(MANDATORY) 확인한다.
 * 이 클래스는 트랜잭션 없이 돌므로 DB 에 쓰는 준비 코드를 두지 않는다.
 */
@SpringBootTest
@ActiveProfiles("test")
class TripVersionServiceTransactionTest {

    @Autowired
    private TripVersionService tripVersionService;

    @Test
    void advance_withoutTransaction_throws() {
        assertThatThrownBy(() -> tripVersionService.advance(-1L, 0L))
                .isInstanceOf(IllegalTransactionStateException.class);
    }
}
