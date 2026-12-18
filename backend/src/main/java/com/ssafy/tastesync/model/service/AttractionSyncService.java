package com.ssafy.tastesync.model.service;

import java.util.List;

import com.ssafy.tastesync.model.dto.response.AttractionSyncLogResponse;
import com.ssafy.tastesync.model.dto.response.AttractionSyncResponse;

/** 관광지 데이터 동기화 (설계 그림 3-17, 명세 F14). 관리자(ADMIN) 실행 또는 매일 04:00 스케줄러. */
public interface AttractionSyncService {

    /**
     * 시도 하나를 관광공사 API 기준으로 맞춘다.
     *
     * @param requestedBy 실행한 관리자. 스케줄러면 null
     * @throws com.ssafy.tastesync.common.BusinessException G002 없는 시도, G004 실행 중, G003 관광공사 API 오류
     */
    AttractionSyncResponse sync(Integer sidoCode, boolean fullSync, Long requestedBy);

    /** 최근 기록, 시작 시각 내림차순. */
    List<AttractionSyncLogResponse> getRecentLogs(int size);
}
