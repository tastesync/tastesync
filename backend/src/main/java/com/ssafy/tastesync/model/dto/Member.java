package com.ssafy.tastesync.model.dto;

import java.time.LocalDateTime;

import com.ssafy.tastesync.model.dto.enums.MemberRole;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * members 테이블. passwordHash 는 응답으로 내보내지 않는다. (응답은 MemberResponse)
 */
@Getter
@Setter
@NoArgsConstructor
public class Member {

    private Long mno;
    private String email;
    private String passwordHash;
    private String name;
    private MemberRole role;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static Member newUser(String email, String passwordHash, String name) {
        Member member = new Member();
        member.setEmail(email);
        member.setPasswordHash(passwordHash);
        member.setName(name);
        member.setRole(MemberRole.USER);
        return member;
    }
}
