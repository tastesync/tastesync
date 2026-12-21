package com.ssafy.tastesync.model.dto.request;

import jakarta.validation.constraints.NotBlank;

/**
 * 회원 탈퇴. 본인 확인을 위해 비밀번호를 받는다. (틀리면 M003)
 */
public record MemberWithdrawRequest(@NotBlank String password) {
}
