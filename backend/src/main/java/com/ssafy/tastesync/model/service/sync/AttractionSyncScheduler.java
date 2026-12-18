package com.ssafy.tastesync.model.service.sync;

import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.ssafy.tastesync.config.TourApiProperties;
import com.ssafy.tastesync.model.service.AttractionSyncService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 매일 04:00(KST)에 scheduledSidoCodes 의 시도만 동기화한다 (설계 그림 3-17, 명세 F14 자동 실행).
 * 운영(prod) 프로필에서만 켠다. 로컬·테스트는 스케줄러를 끈다 (구현·운영 6.3).
 * 한 시도가 실패해도 다음 시도는 계속한다. 실패는 기록(attraction_sync_logs)에 남아 S09 에서 본다.
 */
@Slf4j
@Component
@Profile("prod")
@EnableScheduling
@RequiredArgsConstructor
public class AttractionSyncScheduler {

    private final TourApiProperties properties;
    private final AttractionSyncService attractionSyncService;

    @Scheduled(cron = "0 0 4 * * *", zone = "Asia/Seoul")
    public void runDaily() {
        for (Integer sidoCode : properties.scheduledSidoCodes()) {
            try {
                attractionSyncService.sync(sidoCode, false, null);
            } catch (RuntimeException e) {
                log.warn("매일 관광지 동기화 실패: sido={}, {}", sidoCode, e.getMessage());
            }
        }
    }
}
