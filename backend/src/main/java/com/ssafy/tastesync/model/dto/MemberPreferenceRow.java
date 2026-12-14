package com.ssafy.tastesync.model.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 참여자 한 명의 선호 (설계 그림 3-20). trip_members 에 회원 이름과 trip_preferences 를 LEFT JOIN 한 결과.
 * 아직 입력하지 않은 참여자는 interestTags 가 null 이다.
 */
@Getter
@Setter
@NoArgsConstructor
public class MemberPreferenceRow {

    private Long mno;
    private String name;
    private String interestTags;
}
