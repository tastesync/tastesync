package com.ssafy.tastesync.model.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.model.dao.TripDao;
import com.ssafy.tastesync.model.dao.TripDayDao;
import com.ssafy.tastesync.model.dao.TripMemberDao;
import com.ssafy.tastesync.model.dto.TripDay;
import com.ssafy.tastesync.model.dto.TripMember;
import com.ssafy.tastesync.model.dto.enums.TripRole;

@ExtendWith(MockitoExtension.class)
class TripAccessServiceTest {

    private static final Long TRIP_ID = 10L;
    private static final Long MNO = 1L;

    @Mock
    private TripDao tripDao;
    @Mock
    private TripMemberDao tripMemberDao;
    @Mock
    private TripDayDao tripDayDao;

    @InjectMocks
    private TripAccessService tripAccessService;

    @Test
    void requireMember_member_returnsMember() {
        given(tripMemberDao.findByTripIdAndMno(TRIP_ID, MNO)).willReturn(TripMember.of(TRIP_ID, MNO, TripRole.MEMBER));

        assertThat(tripAccessService.requireMember(TRIP_ID, MNO).getRole()).isEqualTo(TripRole.MEMBER);
    }

    @Test
    void requireMember_notMember_throwsA004() {
        given(tripDao.existsById(TRIP_ID)).willReturn(true);

        assertCode(() -> tripAccessService.requireMember(TRIP_ID, MNO), ResCode.A004);
    }

    @Test
    void requireMember_noTrip_throwsT001() {
        given(tripDao.existsById(TRIP_ID)).willReturn(false);

        assertCode(() -> tripAccessService.requireMember(TRIP_ID, MNO), ResCode.T001);
    }

    @Test
    void requireOwner_owner_returnsMember() {
        given(tripMemberDao.findByTripIdAndMno(TRIP_ID, MNO)).willReturn(TripMember.of(TRIP_ID, MNO, TripRole.OWNER));

        assertThat(tripAccessService.requireOwner(TRIP_ID, MNO).isOwner()).isTrue();
    }

    @Test
    void requireOwner_member_throwsA004() {
        given(tripMemberDao.findByTripIdAndMno(TRIP_ID, MNO)).willReturn(TripMember.of(TRIP_ID, MNO, TripRole.MEMBER));

        assertCode(() -> tripAccessService.requireOwner(TRIP_ID, MNO), ResCode.A004);
    }

    @Test
    void requireDay_sameTrip_returnsDay() {
        given(tripDayDao.findById(100L)).willReturn(TripDay.of(TRIP_ID, 1, LocalDate.of(2026, 12, 24)));

        assertThat(tripAccessService.requireDay(TRIP_ID, 100L).getDayNo()).isEqualTo(1);
    }

    @Test
    void requireDay_otherTrip_throwsT002() {
        given(tripDayDao.findById(100L)).willReturn(TripDay.of(99L, 1, LocalDate.of(2026, 12, 24)));

        assertCode(() -> tripAccessService.requireDay(TRIP_ID, 100L), ResCode.T002);
    }

    @Test
    void requireDay_noDay_throwsT002() {
        assertCode(() -> tripAccessService.requireDay(TRIP_ID, 100L), ResCode.T002);
    }

    private void assertCode(Runnable call, ResCode code) {
        assertThatThrownBy(call::run).isInstanceOf(BusinessException.class)
                .extracting("resCode").isEqualTo(code);
    }
}
