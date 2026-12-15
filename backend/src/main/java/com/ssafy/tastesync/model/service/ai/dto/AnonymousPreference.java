package com.ssafy.tastesync.model.service.ai.dto;

import java.util.List;

import com.ssafy.tastesync.model.dto.enums.InterestTag;

/**
 * 참여자 한 명의 관심 분야 (설계 그림 3-22, AI 전송용). 이름·이메일·회원 번호는 두지 않는다 (명세 F08 3번).
 */
public record AnonymousPreference(List<InterestTag> interestTags) {
}
