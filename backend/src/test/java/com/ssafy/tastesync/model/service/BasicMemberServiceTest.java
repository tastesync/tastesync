package com.ssafy.tastesync.model.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.model.dao.MemberDao;
import com.ssafy.tastesync.model.dto.Member;
import com.ssafy.tastesync.model.dto.enums.MemberRole;
import com.ssafy.tastesync.model.dto.request.SignupRequest;
import com.ssafy.tastesync.model.dto.response.EmailCheckResponse;
import com.ssafy.tastesync.model.dto.response.MemberResponse;

@ExtendWith(MockitoExtension.class)
class BasicMemberServiceTest {

    @Mock
    private MemberDao memberDao;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private BasicMemberService memberService;

    @BeforeEach
    void setUp() {
        memberService = new BasicMemberService(memberDao, passwordEncoder);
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

    private Member savedMember(Long mno, String email) {
        Member member = Member.newUser(email, "hash", "소영");
        member.setMno(mno);
        member.setCreatedAt(LocalDateTime.of(2026, 12, 11, 10, 0));
        return member;
    }
}
