package com.ssafy.tastesync.model.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** interest_tag_mappings 한 행. 관광공사 분류체계 코드(1~3단계 중 하나) → InterestTag 이름 (F14). */
@Getter
@Setter
@NoArgsConstructor
public class InterestTagMapping {

    private String lclsCode;
    private String interestTag;
}
