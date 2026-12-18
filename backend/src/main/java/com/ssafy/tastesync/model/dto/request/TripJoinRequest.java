package com.ssafy.tastesync.model.dto.request;

import jakarta.validation.constraints.NotBlank;

/**
 * 초대 코드로 참여. 앞뒤 공백과 소문자는 서버가 정리한다.
 * 형식이 틀린 코드(길이, 문자)는 C001 이 아니라 "없는 코드"와 같이 T006 으로 답한다.
 */
public record TripJoinRequest(@NotBlank String code) {
}
