package com.ssafy.tastesync.model.dto.response;

/**
 * 이메일 중복 확인. email 은 정규화(trim, 소문자)한 값이다.
 */
public record EmailCheckResponse(String email, boolean available) {
}
