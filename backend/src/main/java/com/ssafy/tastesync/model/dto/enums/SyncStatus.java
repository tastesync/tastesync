package com.ssafy.tastesync.model.dto.enums;

/** 관광지 동기화 실행 상태 (설계 그림 3-18). attraction_sync_logs.status 에 이름 그대로 저장한다. */
public enum SyncStatus {
    RUNNING,
    SUCCESS,
    FAILED
}
