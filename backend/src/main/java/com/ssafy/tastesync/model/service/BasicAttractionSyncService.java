package com.ssafy.tastesync.model.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.model.dao.AttractionSyncLogDao;
import com.ssafy.tastesync.model.dao.RegionDao;
import com.ssafy.tastesync.model.dto.AttractionSyncLog;
import com.ssafy.tastesync.model.dto.enums.SyncStatus;
import com.ssafy.tastesync.model.dto.response.AttractionSyncLogResponse;
import com.ssafy.tastesync.model.dto.response.AttractionSyncResponse;
import com.ssafy.tastesync.model.service.sync.AttractionSyncWriter;
import com.ssafy.tastesync.model.service.sync.SyncCount;
import com.ssafy.tastesync.model.service.sync.TagClassifier;
import com.ssafy.tastesync.model.service.tourapi.TourApiClient;
import com.ssafy.tastesync.model.service.tourapi.TourApiPage;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 관광지 동기화 (설계 그림 3-17, 교류도 4-16). 트랜잭션을 붙이지 않는다.
 * 외부 API 를 부르는 동안 잠금을 잡지 않도록 페이지마다 AttractionSyncWriter 가 따로 커밋한다.
 * 중간에 실패하면 저장한 페이지는 남고 FAILED 로 기록한다. 다음 실행은 마지막 SUCCESS 이후를 다시 받으므로 이어진다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BasicAttractionSyncService implements AttractionSyncService {

    /** 이 시간이 지난 RUNNING 은 서버가 꺼져 남은 것으로 보고 실패 처리한다 (명세 F14). */
    static final int STALE_MINUTES = 30;
    static final String STALE_MESSAGE = "서버가 실행 중에 멈춰 끝나지 않은 동기화";
    private static final int ERROR_MESSAGE_MAX = 500;

    private final TourApiClient tourApiClient;
    private final AttractionSyncWriter syncWriter;
    private final AttractionSyncLogDao syncLogDao;
    private final RegionDao regionDao;
    private final TagClassifier tagClassifier;

    @Override
    public AttractionSyncResponse sync(Integer sidoCode, boolean fullSync, Long requestedBy) {
        if (sidoCode == null || !regionDao.existsSido(sidoCode)) {
            throw new BusinessException(ResCode.G002);
        }
        AttractionSyncLog log = start(sidoCode, requestedBy);
        SyncCount count = SyncCount.ZERO;
        try {
            LocalDateTime since = fullSync ? null : syncLogDao.findLastSuccessAt(sidoCode);
            tagClassifier.loadRules();
            int pageNo = 1;
            TourApiPage page;
            do {
                page = tourApiClient.fetchSyncList(sidoCode, since, pageNo++);
                if (!page.items().isEmpty()) {
                    count = count.plus(syncWriter.writePage(page.items()));
                }
            } while (page.hasMore());
        } catch (RuntimeException e) {
            finish(log, count, errorMessage(e));
            throw e;
        }
        finish(log, count, null);
        return AttractionSyncResponse.from(log);
    }

    @Override
    public List<AttractionSyncLogResponse> getRecentLogs(int size) {
        syncLogDao.failStale(STALE_MINUTES, STALE_MESSAGE);
        return syncLogDao.findRecent(size).stream().map(AttractionSyncLogResponse::from).toList();
    }

    /**
     * 같은 시도가 실행 중이면 G004, 아니면 RUNNING 기록을 남긴다 (교류도 4-16 4).
     * 확인과 기록 사이에 다른 요청이 끼지 않게 이 서버 안에서는 한 번에 하나만 들어온다.
     */
    private synchronized AttractionSyncLog start(Integer sidoCode, Long requestedBy) {
        syncLogDao.failStale(STALE_MINUTES, STALE_MESSAGE);
        if (syncLogDao.existsRunning(sidoCode, STALE_MINUTES)) {
            throw new BusinessException(ResCode.G004);
        }
        AttractionSyncLog log = new AttractionSyncLog();
        log.setSidoCode(sidoCode);
        log.setRequestedBy(requestedBy);
        log.setStatus(SyncStatus.RUNNING);
        log.setStartedAt(LocalDateTime.now());
        syncLogDao.insert(log);
        return log;
    }

    private void finish(AttractionSyncLog log, SyncCount count, String error) {
        log.setStatus(error == null ? SyncStatus.SUCCESS : SyncStatus.FAILED);
        log.setFinishedAt(LocalDateTime.now());
        log.setFetchedCount(count.fetched());
        log.setInsertedCount(count.inserted());
        log.setUpdatedCount(count.updated());
        log.setSkippedCount(count.skipped());
        log.setErrorMessage(error);
        syncLogDao.finish(log);
        BasicAttractionSyncService.log.info("관광지 동기화 {}: sido={}, 받음 {}, 추가 {}, 갱신 {}, 건너뜀 {}", log.getStatus(),
                log.getSidoCode(), count.fetched(), count.inserted(), count.updated(), count.skipped());
    }

    /** 기록용 오류 문장. 업무 예외는 안내 문구와 원인, 그 밖은 예외 종류만 남긴다. */
    private static String errorMessage(RuntimeException e) {
        String message = e instanceof BusinessException business
                ? business.getResCode().getMsg() + (business.getDetail() == null ? "" : " " + business.getDetail())
                : "서버 오류 (" + e.getClass().getSimpleName() + ")";
        return message.length() <= ERROR_MESSAGE_MAX ? message : message.substring(0, ERROR_MESSAGE_MAX);
    }
}
