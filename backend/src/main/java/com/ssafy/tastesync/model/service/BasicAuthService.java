package com.ssafy.tastesync.model.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.model.dao.MemberDao;
import com.ssafy.tastesync.model.dto.Member;
import com.ssafy.tastesync.model.dto.request.LoginRequest;
import com.ssafy.tastesync.model.dto.response.LoginResponse;
import com.ssafy.tastesync.model.dto.response.MemberResponse;
import com.ssafy.tastesync.security.JwtTokenProvider;

/**
 * 로그인만 맡는다. 로그아웃은 서버에서 할 일이 없다. (토큰은 클라이언트가 지운다)
 */
@Service
@Transactional(readOnly = true)
public class BasicAuthService implements AuthService {

    private final MemberDao memberDao;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final long expiresInSeconds;
    /** 없는 이메일에도 matches 를 실행해 응답 시간으로 회원 여부를 알 수 없게 한다. */
    private final String dummyHash;

    public BasicAuthService(MemberDao memberDao, PasswordEncoder passwordEncoder, JwtTokenProvider jwtTokenProvider,
                            @Value("${jwt.validity-minutes}") long validityMinutes) {
        this.memberDao = memberDao;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.expiresInSeconds = validityMinutes * 60;
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    @Override
    public LoginResponse login(LoginRequest request) {
        // 1. 이메일로 회원을 조회한다. (가입 때와 같은 규칙으로 정규화)
        Member member = memberDao.findByEmail(MemberEmails.normalize(request.email()));

        // 2. 비밀번호를 확인한다. 저장된 값은 해시이므로 equals 가 아니라 matches 로 비교한다.
        String hash = member == null ? dummyHash : member.getPasswordHash();
        boolean matched = passwordEncoder.matches(request.password(), hash);

        // 3. 실패하면 회원이 없는지, 비밀번호가 틀렸는지 구분하지 않고 A005 로 응답한다.
        if (member == null || !matched) {
            throw new BusinessException(ResCode.A005);
        }

        // 4. 성공하면 Access Token 을 발급해 회원 정보와 함께 돌려준다. (Refresh Token 은 쓰지 않는다)
        String token = jwtTokenProvider.createAccessToken(member.getMno(), member.getRole().name());
        return new LoginResponse(token, LoginResponse.BEARER, expiresInSeconds, MemberResponse.from(member));
    }
}
