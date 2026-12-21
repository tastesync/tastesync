package com.ssafy.tastesync.model.service;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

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

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BasicMemberService implements MemberService {

    private final MemberDao memberDao;
    private final PasswordEncoder passwordEncoder;
    private final TripDao tripDao;
    private final TripMemberDao tripMemberDao;
    private final PostService postService;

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

    /**
     * 회원 행을 먼저 잠가, 확인한 뒤에 다른 요청이 이 회원의 여행이나 글을 새로 만들지 못하게 한다.
     * READ_COMMITTED: 잠금을 기다리는 동안 다른 요청이 커밋한 여행도 보고 M004 로 막는다.
     */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void withdraw(Long mno, MemberWithdrawRequest request) {
        Member member = memberDao.lockById(mno);
        if (member == null) {
            throw new BusinessException(ResCode.M002);
        }
        // 관리자는 초기 데이터로만 만들고 동기화 기록(attraction_sync_logs)이 참조하므로 탈퇴할 수 없다.
        if (member.getRole() == MemberRole.ADMIN) {
            throw new BusinessException(ResCode.A004);
        }
        if (!passwordEncoder.matches(request.password(), member.getPasswordHash())) {
            throw new BusinessException(ResCode.M003);
        }
        if (tripDao.existsByOwner(mno)) {
            throw new BusinessException(ResCode.M004);
        }

        // 회원을 참조하는 행을 먼저 지운다. (외래 키가 RESTRICT)
        tripMemberDao.deleteByMno(mno);
        postService.deleteAllByAuthor(mno);
        memberDao.delete(mno);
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
