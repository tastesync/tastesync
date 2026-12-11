package com.ssafy.tastesync.model.dto.response;

import java.time.LocalDateTime;

import com.ssafy.tastesync.model.dto.Member;
import com.ssafy.tastesync.model.dto.enums.MemberRole;

/**
 * 회원 정보 응답. 비밀번호 해시는 넣지 않는다.
 */
public record MemberResponse(Long mno, String email, String name, MemberRole role, LocalDateTime createdAt) {

    public static MemberResponse from(Member member) {
        return new MemberResponse(member.getMno(), member.getEmail(), member.getName(),
                member.getRole(), member.getCreatedAt());
    }
}
