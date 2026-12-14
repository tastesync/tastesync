package com.ssafy.tastesync.model.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * content_types 테이블. 관광지 유형(12 관광지, 39 음식점 등).
 */
@Getter
@Setter
@NoArgsConstructor
public class ContentType {

    private Integer contentTypeId;
    private String contentTypeName;
}
