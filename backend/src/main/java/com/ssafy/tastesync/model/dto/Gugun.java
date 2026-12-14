package com.ssafy.tastesync.model.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * guguns 테이블. 구군 코드는 시도 코드와 함께여야 하나로 정해진다.
 */
@Getter
@Setter
@NoArgsConstructor
public class Gugun {

    private Integer sidoCode;
    private Integer gugunCode;
    private String gugunName;
}
