package com.ssafy.tastesync.model.dto;

import java.time.LocalDateTime;

import com.ssafy.tastesync.model.dto.enums.SyncStatus;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** attraction_sync_logs 한 행. 동기화 실행마다 하나 (F14). */
@Getter
@Setter
@NoArgsConstructor
public class AttractionSyncLog {

    private Long syncId;
    private Integer sidoCode;
    /** 실행한 관리자. null 이면 스케줄러 */
    private Long requestedBy;
    private SyncStatus status;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private int fetchedCount;
    private int insertedCount;
    private int updatedCount;
    private int skippedCount;
    private String errorMessage;
}
