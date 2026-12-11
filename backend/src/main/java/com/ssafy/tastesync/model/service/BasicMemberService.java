package com.ssafy.tastesync.model.service;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.model.dao.MemberDao;
import com.ssafy.tastesync.model.dto.Member;
import com.ssafy.tastesync.model.dto.request.MemberUpdateRequest;
import com.ssafy.tastesync.model.dto.request.PasswordChangeRequest;
import com.ssafy.tastesync.model.dto.request.SignupRequest;
import com.ssafy.tastesync.model.dto.response.EmailCheckResponse;
import com.ssafy.tastesync.model.dto.response.MemberResponse;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BasicMemberService implements MemberService {

    private final MemberDao memberDao;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public MemberResponse create(SignupRequest request) {
        String email = MemberEmails.normalize(request.email());
        if (memberDao.existsByEmail(email)) {
            throw new BusinessException(ResCode.M001);
        }

        // 비밀번호는 PasswordEncoder 로 인코딩해서 저장한다. 원문은 어디에도 남기지 않는다.
        Member member = Member.newUser(email, passwordEncoder.encode(request.password()), request.name().trim());
        try {
            memberDao.insert(member);
        } catch (DuplicateKeyException e) {
            // 중복 확인과 저장 사이에 같은 이메일로 먼저 가입한 경우 (uk_members_email)
            throw new BusinessException(ResCode.M001);
        }
        return getMe(member.getMno());
    }

    @Override
    public EmailCheckResponse isEmailAvailable(String email) {
        String normalized = MemberEmails.normalize(email);
        return new EmailCheckResponse(normalized, !memberDao.existsByEmail(normalized));
    }

    @Override
    public MemberResponse getMe(Long mno) {
        return MemberResponse.from(requireMember(mno));
    }

    @Override
    @Transactional
    public MemberResponse updateMe(Long mno, MemberUpdateRequest request) {
        requireMember(mno);
        memberDao.updateName(mno, request.name().trim());
        return getMe(mno);
    }

    @Override
    @Transactional
    public void changePassword(Long mno, PasswordChangeRequest request) {
        Member member = requireMember(mno);
        // 저장된 값은 해시이므로 equals 가 아니라 matches 로 비교한다.
        if (!passwordEncoder.matches(request.currentPassword(), member.getPasswordHash())) {
            throw new BusinessException(ResCode.M003);
        }
        memberDao.updatePassword(mno, passwordEncoder.encode(request.newPassword()));
    }

    /** 회원을 조회한다. 없으면 M002. (토큰은 유효하지만 회원이 지워진 경우) */
    private Member requireMember(Long mno) {
        Member member = memberDao.findById(mno);
        if (member == null) {
            throw new BusinessException(ResCode.M002);
        }
        return member;
    }
}
