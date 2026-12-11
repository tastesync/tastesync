package com.ssafy.tastesync.model.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.model.dao.TripDao;

/** 트랜잭션 전파(MANDATORY)와 실제 UPDATE 는 TripDaoIntegrationTest 에서 확인한다. */
@ExtendWith(MockitoExtension.class)
class TripVersionServiceTest {

    @Mock
    private TripDao tripDao;

    @InjectMocks
    private TripVersionService tripVersionService;

    @Test
    void advance_sameVersion_returnsNextVersion() {
        given(tripDao.updateVersion(10L, 3L)).willReturn(1);

        assertThat(tripVersionService.advance(10L, 3L)).isEqualTo(4L);
    }

    @Test
    void advance_oldVersion_throwsConflict() {
        given(tripDao.updateVersion(10L, 2L)).willReturn(0);

        assertThatThrownBy(() -> tripVersionService.advance(10L, 2L))
                .isInstanceOf(BusinessException.class)
                .extracting("resCode").isEqualTo(ResCode.T007);
    }
}
