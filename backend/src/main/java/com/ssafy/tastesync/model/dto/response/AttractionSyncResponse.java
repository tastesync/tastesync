package com.ssafy.tastesync.model.dto.response;

import com.ssafy.tastesync.model.dto.AttractionSyncLog;
import com.ssafy.tastesync.model.dto.enums.SyncStatus;

/**
 * 동기화 실행 결과 (설계 그림 3-18).
 *
 * @param fetchedCount  관광공사에서 받은 변경 건수
 * @param insertedCount 새로 넣은 관광지
 * @param updatedCount  content_id 로 찾아 갱신한 관광지
 * @param skippedCount  표출 중단, 지역 코드 없음·불일치, 모르는 유형으로 건너뛴 건
 */
public record AttractionSyncResponse(
        Long syncId,
        Integer sidoCode,
        SyncStatus status,
        int fetchedCount,
        int insertedCount,
        int updatedCount,
        int skippedCount) {

    public static AttractionSyncResponse from(AttractionSyncLog log) {
        return new AttractionSyncResponse(log.getSyncId(), log.getSidoCode(), log.getStatus(), log.getFetchedCount(),
                log.getInsertedCount(), log.getUpdatedCount(), log.getSkippedCount());
    }
}
