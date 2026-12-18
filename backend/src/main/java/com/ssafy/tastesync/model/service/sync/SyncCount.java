package com.ssafy.tastesync.model.service.sync;

/**
 * 동기화 건수 (설계 그림 3-18 값 객체). 페이지마다 만들어 더해 간다.
 *
 * @param fetched  받은 변경 건수
 * @param inserted 새로 넣은 건수
 * @param updated  갱신한 건수
 * @param skipped  건너뛴 건수 (표출 중단, 지역 코드 없음·불일치, 모르는 유형)
 */
public record SyncCount(int fetched, int inserted, int updated, int skipped) {

    public static final SyncCount ZERO = new SyncCount(0, 0, 0, 0);

    public SyncCount plus(SyncCount other) {
        return new SyncCount(fetched + other.fetched, inserted + other.inserted, updated + other.updated,
                skipped + other.skipped);
    }
}
