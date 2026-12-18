package com.ssafy.tastesync.model.dto.response;

import java.time.LocalDateTime;

import com.ssafy.tastesync.model.dto.AttractionSyncLog;
import com.ssafy.tastesync.model.dto.enums.SyncStatus;

/**
 * 동기화 기록 한 건 (설계 그림 3-18). 관리자 화면(S09)의 최근 기록 목록.
 *
 * @param requestedBy 실행한 관리자 회원 번호. null 이면 스케줄러
 */
public record AttractionSyncLogResponse(
        Long syncId,
        Integer sidoCode,
        SyncStatus status,
        Long requestedBy,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        int insertedCount,
        int updatedCount,
        int skippedCount,
        String errorMessage) {

    public static AttractionSyncLogResponse from(AttractionSyncLog log) {
        return new AttractionSyncLogResponse(log.getSyncId(), log.getSidoCode(), log.getStatus(), log.getRequestedBy(),
                log.getStartedAt(), log.getFinishedAt(), log.getInsertedCount(), log.getUpdatedCount(),
                log.getSkippedCount(), log.getErrorMessage());
    }
}
