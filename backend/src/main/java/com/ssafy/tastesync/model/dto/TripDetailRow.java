package com.ssafy.tastesync.model.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 여행 상세의 여행 정보. trips 에 시도 이름을 붙인 조인 결과.
 */
@Getter
@Setter
@NoArgsConstructor
public class TripDetailRow extends Trip {

    private String sidoName;
}
