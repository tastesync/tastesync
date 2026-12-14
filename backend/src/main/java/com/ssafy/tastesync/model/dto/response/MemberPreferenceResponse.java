package com.ssafy.tastesync.model.dto.response;

import java.util.List;

import com.ssafy.tastesync.model.dto.MemberPreferenceRow;
import com.ssafy.tastesync.model.dto.enums.InterestTag;

/**
 * 참여자 한 명의 관심 분야 (설계 그림 3-20). submitted 가 false 면 아직 입력하지 않은 사람이다 (태그는 빈 목록).
 */
public record MemberPreferenceResponse(
        String name,
        List<InterestTag> interestTags,
        boolean submitted) {

    public static MemberPreferenceResponse from(MemberPreferenceRow row) {
        return new MemberPreferenceResponse(row.getName(), InterestTag.fromCsv(row.getInterestTags()),
                row.getInterestTags() != null);
    }
}
