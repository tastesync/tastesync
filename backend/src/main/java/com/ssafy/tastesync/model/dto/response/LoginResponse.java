package com.ssafy.tastesync.model.dto.response;

/**
 * 로그인 응답. expiresIn 은 초 단위다.
 */
public record LoginResponse(String accessToken, String tokenType, long expiresIn, MemberResponse member) {

    public static final String BEARER = "Bearer";
}
