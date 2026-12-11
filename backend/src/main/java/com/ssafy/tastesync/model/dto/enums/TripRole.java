package com.ssafy.tastesync.model.dto.enums;

/**
 * 여행 안에서의 역할. trip_members.role 과 같은 값이다.
 * 방장(OWNER)은 여행마다 1명이고, 여행을 만든 회원이다.
 */
public enum TripRole {
    OWNER,
    MEMBER
}
