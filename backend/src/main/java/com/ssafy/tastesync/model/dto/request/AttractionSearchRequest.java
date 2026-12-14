package com.ssafy.tastesync.model.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/**
 * 관광지 검색 조건 (쿼리 파라미터, 설계 그림 3-16).
 * 시도는 필수다. 키워드 검색이 LIKE 라 인덱스를 못 쓰기 때문이다 (개발사이클 F02).
 * 시도·구군 검사(G002)와 페이지 기본값·상한(최대 50)은 서비스가 정한다.
 * page·size 는 설계 그림의 int 대신 Integer 다. 쿼리에 없을 때 Spring 이 기본형에 null 을 넣지 못해 C001 이 되기 때문이다.
 */
public record AttractionSearchRequest(
        @Schema(description = "시도 코드. 필수", example = "39") Integer sidoCode,
        @Schema(description = "구군 코드. 시도 코드와 함께 보낸다", example = "4") Integer gugunCode,
        @Schema(description = "관광지 유형", example = "12") Integer contentTypeId,
        @Schema(description = "이름 키워드", example = "오름") @Size(max = 100) String keyword,
        @Schema(description = "페이지. 1부터. 없거나 1보다 작으면 1", example = "1") Integer page,
        @Schema(description = "페이지 크기. 최대 50 (넘으면 50). 없거나 1보다 작으면 20", example = "20") Integer size) {
}
