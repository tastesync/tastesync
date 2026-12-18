package com.ssafy.tastesync.model.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.config.TripPolicyProperties;
import com.ssafy.tastesync.model.dao.TripDao;
import com.ssafy.tastesync.model.dao.TripInviteDao;
import com.ssafy.tastesync.model.dao.TripMemberDao;
import com.ssafy.tastesync.model.dto.TripInvite;
import com.ssafy.tastesync.model.dto.TripMember;
import com.ssafy.tastesync.model.dto.enums.TripRole;
import com.ssafy.tastesync.model.dto.response.InviteResponse;
import com.ssafy.tastesync.model.dto.response.TripJoinResponse;

@ExtendWith(MockitoExtension.class)
class BasicInviteServiceTest {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 16, 10, 0);
    private static final Long OWNER = 1L;
    private static final Long GUEST = 2L;
    private static final Long TRIP_ID = 10L;
    private static final String CODE = "JEJU4K9X";

    @Mock
    private TripInviteDao tripInviteDao;
    @Mock
    private TripDao tripDao;
    @Mock
    private TripMemberDao tripMemberDao;
    @Mock
    private TripAccessService tripAccessService;
    @Mock
    private InviteCodeGenerator inviteCodeGenerator;

    private BasicInviteService inviteService;

    @BeforeEach
    void setUp() {
        inviteService = new BasicInviteService(tripInviteDao, tripDao, tripMemberDao, tripAccessService,
                inviteCodeGenerator, new TripPolicyProperties(6, 24, 8, 10),
                Clock.fixed(NOW.atZone(KST).toInstant(), KST));
    }

    // ---------- 발급 ----------

    @Test
    void issue_owner_expiresOldCodeThenSavesNewOneFor24Hours() {
        given(inviteCodeGenerator.generate()).willReturn(CODE);

        InviteResponse response = inviteService.issue(OWNER, TRIP_ID);

        assertThat(response.code()).isEqualTo(CODE);
        assertThat(response.expiresAt()).isEqualTo(NOW.plusHours(24));
        assertThat(response.expired()).isFalse();
        InOrder order = inOrder(tripAccessService, tripInviteDao);
        order.verify(tripAccessService).requireOwner(TRIP_ID, OWNER);
        order.verify(tripInviteDao).expireActive(TRIP_ID, NOW);
        ArgumentCaptor<TripInvite> saved = ArgumentCaptor.forClass(TripInvite.class);
        order.verify(tripInviteDao).insert(saved.capture());
        assertThat(saved.getValue().getCreatedBy()).isEqualTo(OWNER);
    }

    @Test
    void issue_notOwner_throwsA004WithoutTouchingCodes() {
        given(tripAccessService.requireOwner(TRIP_ID, GUEST)).willThrow(new BusinessException(ResCode.A004));

        assertCode(() -> inviteService.issue(GUEST, TRIP_ID), ResCode.A004);
        verify(tripInviteDao, never()).expireActive(anyLong(), any());
        verify(tripInviteDao, never()).insert(any());
    }

    @Test
    void issue_duplicateCode_retriesWithNewCode() {
        given(inviteCodeGenerator.generate()).willReturn("AAAAAAAA", CODE);
        willThrow(new DuplicateKeyException("dup")).willReturn(1).given(tripInviteDao).insert(any());

        InviteResponse response = inviteService.issue(OWNER, TRIP_ID);

        assertThat(response.code()).isEqualTo(CODE);
        verify(tripInviteDao, times(2)).insert(any());
    }

    @Test
    void issue_duplicateEveryTime_givesUpAfterThreeTries() {
        given(inviteCodeGenerator.generate()).willReturn(CODE);
        willThrow(new DuplicateKeyException("dup")).given(tripInviteDao).insert(any());

        assertThatThrownBy(() -> inviteService.issue(OWNER, TRIP_ID)).isInstanceOf(DuplicateKeyException.class);
        verify(tripInviteDao, times(BasicInviteService.MAX_CODE_ATTEMPTS)).insert(any());
    }

    // ---------- 참여 ----------

    @Test
    void join_newMember_insertsMemberRoleWithoutVersion() {
        givenValidInvite();
        given(tripDao.lockById(TRIP_ID)).willReturn(TRIP_ID);
        given(tripMemberDao.findByTripIdAndMno(TRIP_ID, GUEST))
                .willReturn(null, joined(TripRole.MEMBER));
        given(tripMemberDao.countByTripId(TRIP_ID)).willReturn(5);

        TripJoinResponse response = inviteService.join(GUEST, " jeju4k9x ");

        assertThat(response.alreadyJoined()).isFalse();
        assertThat(response.role()).isEqualTo(TripRole.MEMBER);
        ArgumentCaptor<TripMember> saved = ArgumentCaptor.forClass(TripMember.class);
        InOrder order = inOrder(tripDao, tripMemberDao);
        order.verify(tripDao).lockById(TRIP_ID);
        order.verify(tripMemberDao).countByTripId(TRIP_ID);
        order.verify(tripMemberDao).insert(saved.capture());
        assertThat(saved.getValue().getRole()).isEqualTo(TripRole.MEMBER);
        verify(tripDao, never()).updateVersion(anyLong(), anyLong());
    }

    @Test
    void join_alreadyMember_returnsExistingEvenWhenFull() {
        givenValidInvite();
        given(tripDao.lockById(TRIP_ID)).willReturn(TRIP_ID);
        given(tripMemberDao.findByTripIdAndMno(TRIP_ID, GUEST)).willReturn(joined(TripRole.MEMBER));

        TripJoinResponse response = inviteService.join(GUEST, CODE);

        assertThat(response.alreadyJoined()).isTrue();
        verify(tripMemberDao, never()).countByTripId(anyLong());
        verify(tripMemberDao, never()).insert(any());
    }

    @Test
    void join_full_throwsT008() {
        givenValidInvite();
        given(tripDao.lockById(TRIP_ID)).willReturn(TRIP_ID);
        given(tripMemberDao.countByTripId(TRIP_ID)).willReturn(6);

        assertCode(() -> inviteService.join(GUEST, CODE), ResCode.T008);
        verify(tripMemberDao, never()).insert(any());
    }

    @Test
    void join_expiredCode_throwsT006() {
        given(tripInviteDao.findByCode(CODE)).willReturn(TripInvite.of(TRIP_ID, CODE, NOW, OWNER));

        assertCode(() -> inviteService.join(GUEST, CODE), ResCode.T006);
        verify(tripDao, never()).lockById(anyLong());
    }

    @Test
    void join_unknownCode_throwsT006() {
        assertCode(() -> inviteService.join(GUEST, CODE), ResCode.T006);
    }

    @Test
    void join_malformedCode_throwsT006WithoutLookup() {
        assertCode(() -> inviteService.join(GUEST, "JEJU-4K9"), ResCode.T006);
        assertCode(() -> inviteService.join(GUEST, "SHORT"), ResCode.T006);
        verify(tripInviteDao, never()).findByCode(anyString());
    }

    private void givenValidInvite() {
        given(tripInviteDao.findByCode(CODE)).willReturn(TripInvite.of(TRIP_ID, CODE, NOW.plusSeconds(1), OWNER));
    }

    private TripMember joined(TripRole role) {
        TripMember member = TripMember.of(TRIP_ID, GUEST, role);
        member.setJoinedAt(NOW);
        return member;
    }

    private void assertCode(Runnable call, ResCode code) {
        assertThatThrownBy(call::run).isInstanceOf(BusinessException.class)
                .extracting("resCode").isEqualTo(code);
    }
}
