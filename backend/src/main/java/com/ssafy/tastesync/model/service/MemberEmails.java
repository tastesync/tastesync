package com.ssafy.tastesync.model.service;

import java.util.Locale;

/**
 * 이메일은 trim 후 소문자로 저장하고 비교한다. 가입·중복 확인·로그인이 모두 이 규칙을 쓴다.
 */
final class MemberEmails {

    private MemberEmails() {
    }

    static String normalize(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
