package com.ssafy.tastesync.model.dto.enums;

import java.util.Arrays;
import java.util.List;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 관심 분야 태그 9개 (설계 그림 3-20). 장소 태그(attractions.interest_tags)와 동행자 선호(trip_preferences.interest_tags)가
 * 같은 목록을 쓰고, DB 에는 이름을 쉼표로 이어 저장한다. (B 제공, A 와 공용)
 * 표시 이름은 개발사이클 F02·화면 명세서 v3 S04-d 를 따른다. 이름은 data-pilot.sql, data-tag-mappings.sql 의 문자열과 같아야 한다.
 */
@Getter
@RequiredArgsConstructor
public enum InterestTag {

    NATURE("자연"),
    SEA("바다"),
    HISTORY("역사·전통"),
    CULTURE_ART("문화·예술"),
    RESTAURANT("맛집"),
    CAFE("카페"),
    SHOPPING("쇼핑"),
    LEPORTS("체험·레포츠"),
    NIGHT_VIEW("야경");

    /** 화면에 보여줄 이름. */
    private final String label;

    /**
     * DB 의 쉼표 문자열을 태그 목록으로 바꾼다. null·빈 문자열은 빈 목록이다.
     * 모르는 이름은 건너뛴다 (동기화가 넣은 값이 섞여도 응답이 깨지지 않게).
     */
    public static List<InterestTag> fromCsv(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .flatMap(name -> Arrays.stream(values()).filter(tag -> tag.name().equals(name)))
                .toList();
    }
}
