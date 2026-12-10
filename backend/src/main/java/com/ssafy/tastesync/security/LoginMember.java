package com.ssafy.tastesync.security;

/**
 * 토큰에서 꺼낸 로그인 회원. Controller 에서 {@code @AuthenticationPrincipal LoginMember member} 로 받는다.
 * 회원 번호는 요청 본문으로 받지 않고 항상 여기서 꺼낸다.
 */
public record LoginMember(Long mno, String role) {
}
