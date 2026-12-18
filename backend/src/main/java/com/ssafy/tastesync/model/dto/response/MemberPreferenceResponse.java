package com.ssafy.tastesync.model.dto.response;

import java.util.List;

import com.ssafy.tastesync.model.dto.MemberPreferenceRow;
import com.ssafy.tastesync.model.dto.enums.InterestTag;

/**
 * 참여자 한 명의 관심 분야 (설계 그림 3-20). submitted 가 false 면 아직 입력하지 않은 사람이다 (태그는 빈 목록).
 *
 * @param mno 회원 번호. 그림 3-20 에 없는 필드로, 화면이 목록에서 "나"를 찾아 고른 값을 채우고
 *            S04 참여자 목록과 맞추는 데 쓴다 (8일차 안건 R1). 같은 여행 참여자만 볼 수 있다
 */
public record MemberPreferenceResponse(
        Long mno,
        String name,
        List<InterestTag> interestTags,
        boolean submitted) {

    public static MemberPreferenceResponse from(MemberPreferenceRow row) {
        return new MemberPreferenceResponse(row.getMno(), row.getName(), InterestTag.fromCsv(row.getInterestTags()),
                row.getInterestTags() != null);
    }
}
