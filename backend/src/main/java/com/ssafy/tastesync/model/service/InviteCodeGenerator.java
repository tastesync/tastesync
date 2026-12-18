package com.ssafy.tastesync.model.service;

import java.security.SecureRandom;

import org.springframework.stereotype.Component;

import com.ssafy.tastesync.config.TripPolicyProperties;

import lombok.RequiredArgsConstructor;

/**
 * 추측하기 어려운 초대 코드를 만든다. 영문 대문자와 숫자 36자 중에서 고른다. (F06)
 * 길이는 trip.policy.invite-code-length(기본 8)다.
 */
@Component
@RequiredArgsConstructor
public class InviteCodeGenerator {

    static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";

    private final SecureRandom random = new SecureRandom();
    private final TripPolicyProperties tripPolicy;

    public String generate() {
        StringBuilder code = new StringBuilder(tripPolicy.inviteCodeLength());
        for (int i = 0; i < tripPolicy.inviteCodeLength(); i++) {
            code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }
}
