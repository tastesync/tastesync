package com.ssafy.tastesync.model.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.model.dao.MemberDao;
import com.ssafy.tastesync.model.dao.TripDao;
import com.ssafy.tastesync.model.dao.TripMemberDao;
import com.ssafy.tastesync.model.dto.Member;
import com.ssafy.tastesync.model.dto.enums.MemberRole;
import com.ssafy.tastesync.model.dto.request.MemberUpdateRequest;
import com.ssafy.tastesync.model.dto.request.MemberWithdrawRequest;
import com.ssafy.tastesync.model.dto.request.PasswordChangeRequest;
import com.ssafy.tastesync.model.dto.request.SignupRequest;
import com.ssafy.tastesync.model.dto.response.EmailCheckResponse;
import com.ssafy.tastesync.model.dto.response.MemberResponse;

@ExtendWith(MockitoExtension.class)
class BasicMemberServiceTest {

    @Mock
    private MemberDao memberDao;
    @Mock
    private TripDao tripDao;
    @Mock
    private TripMemberDao tripMemberDao;
    @Mock
    private PostService postService;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private BasicMemberService memberService;

    @BeforeEach
    void setUp() {
        memberService = new BasicMemberService(memberDao, passwordEncoder, tripDao, tripMemberDao, postService);
    }

    @Test
    void create_newEmail_savesLowercaseEmailAndHashedPassword() {
        given(memberDao.existsByEmail("user@example.com")).willReturn(false);
        given(memberDao.insert(any())).willAnswer(invocation -> {
            invocation.<Member>getArgument(0).setMno(1L);
            return 1;
        });
        given(memberDao.findById(1L)).willReturn(savedMember(1L, "user@example.com"));

        MemberResponse response = memberService.create(new SignupRequest("  User@Example.COM ", "password123", "소영"));

        ArgumentCaptor<Member> captor = ArgumentCaptor.forClass(Member.class);
        verify(memberDao).insert(captor.capture());
        Member saved = captor.getValue();
        assertThat(saved.getEmail()).isEqualTo("user@example.com");
        assertThat(saved.getRole()).isEqualTo(MemberRole.USER);
        assertThat(passwordEncoder.matches("password123", saved.getPasswordHash())).isTrue();
        assertThat(response.mno()).isEqualTo(1L);
        assertThat(response.email()).isEqualTo("user@example.com");
    }

    @Test
    void create_duplicateEmail_throwsM001() {
        given(memberDao.existsByEmail("user@example.com")).willReturn(true);

        assertThatThrownBy(() -> memberService.create(new SignupRequest("USER@example.com", "password123", "소영")))
                .isInstanceOf(BusinessException.class)
                .extracting("resCode").isEqualTo(ResCode.M001);
        verify(memberDao, never()).insert(any());
    }

    @Test
    void create_concurrentSignup_throwsM001() {
        given(memberDao.existsByEmail("user@example.com")).willReturn(false);
        given(memberDao.insert(any())).willThrow(new DuplicateKeyException("uk_members_email"));

        assertThatThrownBy(() -> memberService.create(new SignupRequest("user@example.com", "password123", "소영")))
                .isInstanceOf(BusinessException.class)
                .extracting("resCode").isEqualTo(ResCode.M001);
    }

    @Test
    void isEmailAvailable_normalizesEmail() {
        given(memberDao.existsByEmail("user@example.com")).willReturn(true);

        EmailCheckResponse response = memberService.isEmailAvailable(" User@Example.com");

        assertThat(response).isEqualTo(new EmailCheckResponse("user@example.com", false));
    }

    @Test
    void getMe_missingMember_throwsM002() {
        given(memberDao.findById(99L)).willReturn(null);

        assertThatThrownBy(() -> memberService.getMe(99L))
                .isInstanceOf(BusinessException.class)
                .extracting("resCode").isEqualTo(ResCode.M002);
    }

    @Test
    void updateMe_trimsNameAndReturnsUpdatedMember() {
        Member member = savedMember(1L, "user@example.com");
        given(memberDao.findById(1L)).willReturn(member);

        memberService.updateMe(1L, new MemberUpdateRequest("  새이름 "));

        verify(memberDao).updateName(1L, "새이름");
    }

    @Test
    void updateMe_missingMember_throwsM002() {
        given(memberDao.findById(99L)).willReturn(null);

        assertThatThrownBy(() -> memberService.updateMe(99L, new MemberUpdateRequest("새이름")))
                .isInstanceOf(BusinessException.class)
                .extracting("resCode").isEqualTo(ResCode.M002);
        verify(memberDao, never()).updateName(any(), any());
    }

    @Test
    void changePassword_correctCurrentPassword_savesNewHash() {
        Member member = savedMember(1L, "user@example.com");
        member.setPasswordHash(passwordEncoder.encode("old-password"));
        given(memberDao.findById(1L)).willReturn(member);

        memberService.changePassword(1L, new PasswordChangeRequest("old-password", "new-password"));

        ArgumentCaptor<String> hash = ArgumentCaptor.forClass(String.class);
        verify(memberDao).updatePassword(eq(1L), hash.capture());
        assertThat(passwordEncoder.matches("new-password", hash.getValue())).isTrue();
    }

    @Test
    void changePassword_wrongCurrentPassword_throwsM003() {
        Member member = savedMember(1L, "user@example.com");
        member.setPasswordHash(passwordEncoder.encode("old-password"));
        given(memberDao.findById(1L)).willReturn(member);

        assertThatThrownBy(() -> memberService.changePassword(1L,
                new PasswordChangeRequest("wrong-password", "new-password")))
                .isInstanceOf(BusinessException.class)
                .extracting("resCode").isEqualTo(ResCode.M003);
        verify(memberDao, never()).updatePassword(any(), any());
    }

    @Test
    void withdraw_success_locksFirstAndDeletesMemberLast() {
        givenLockedMember(MemberRole.USER);

        memberService.withdraw(1L, new MemberWithdrawRequest("password123"));

        InOrder order = inOrder(memberDao, tripDao, tripMemberDao, postService);
        order.verify(memberDao).lockById(1L);
        order.verify(tripDao).existsByOwner(1L);
        order.verify(tripMemberDao).deleteByMno(1L);
        order.verify(postService).deleteAllByAuthor(1L);
        order.verify(memberDao).delete(1L);
    }

    @Test
    void withdraw_missingMember_throwsM002() {
        assertWithdrawRefused("password123", ResCode.M002);
    }

    @Test
    void withdraw_admin_throwsA004() {
        givenLockedMember(MemberRole.ADMIN);
        assertWithdrawRefused("password123", ResCode.A004);
    }

    @Test
    void withdraw_wrongPassword_throwsM003() {
        givenLockedMember(MemberRole.USER);
        assertWithdrawRefused("wrong-password", ResCode.M003);
    }

    @Test
    void withdraw_tripOwner_throwsM004() {
        givenLockedMember(MemberRole.USER);
        given(tripDao.existsByOwner(1L)).willReturn(true);
        assertWithdrawRefused("password123", ResCode.M004);
    }

    private void givenLockedMember(MemberRole role) {
        Member member = savedMember(1L, "user@example.com");
        member.setRole(role);
        member.setPasswordHash(passwordEncoder.encode("password123"));
        given(memberDao.lockById(1L)).willReturn(member);
    }

    /** 거절되면 아무것도 지우지 않아야 한다. */
    private void assertWithdrawRefused(String password, ResCode expected) {
        assertThatThrownBy(() -> memberService.withdraw(1L, new MemberWithdrawRequest(password)))
                .isInstanceOf(BusinessException.class)
                .extracting("resCode").isEqualTo(expected);
        verifyNoInteractions(tripMemberDao, postService);
        verify(memberDao, never()).delete(any());
    }

    private Member savedMember(Long mno, String email) {
        Member member = Member.newUser(email, "hash", "소영");
        member.setMno(mno);
        member.setCreatedAt(LocalDateTime.of(2026, 12, 11, 10, 0));
        return member;
    }
}
