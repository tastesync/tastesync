package com.ssafy.tastesync.model.dto.response;

import com.ssafy.tastesync.model.dto.enums.InterestTag;

/**
 * 관심 분야 태그 하나 (설계 그림 3-20). code 는 저장·요청에 쓰는 이름, label 은 화면 표시 이름이다.
 */
public record InterestTagResponse(InterestTag code, String label) {

    public static InterestTagResponse from(InterestTag tag) {
        return new InterestTagResponse(tag, tag.getLabel());
    }
}
