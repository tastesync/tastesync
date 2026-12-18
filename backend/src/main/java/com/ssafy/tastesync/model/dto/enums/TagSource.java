package com.ssafy.tastesync.model.dto.enums;

/**
 * 관광지 태그를 누가 붙였는지 (설계 그림 3-18). attractions.tag_source 에 이름 그대로 저장한다.
 * MANUAL 은 시범 데이터(data-pilot.sql)라 동기화가 덮어쓰지 않는다. AUTO 는 분류 대응표로 동기화가 붙인 태그다.
 */
public enum TagSource {
    MANUAL,
    AUTO
}
