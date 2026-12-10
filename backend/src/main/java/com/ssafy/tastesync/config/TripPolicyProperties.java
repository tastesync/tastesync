package com.ssafy.tastesync.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 여행방 정책 수치. (A 담당)
 *
 * @param maxMembers       참여 인원 상한(방장 포함). 기본 6
 * @param inviteTtlHours   초대 코드 유효 시간. 기본 24
 * @param inviteCodeLength 초대 코드 길이. 기본 8
 * @param maxTripDays      여행 기간 상한(일). 넘으면 C001. 기본 10
 */
@ConfigurationProperties(prefix = "trip.policy")
public record TripPolicyProperties(int maxMembers, int inviteTtlHours, int inviteCodeLength, int maxTripDays) {
}
