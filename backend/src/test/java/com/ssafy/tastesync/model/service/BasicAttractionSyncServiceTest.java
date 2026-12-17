package com.ssafy.tastesync.model.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.model.dao.AttractionSyncLogDao;
import com.ssafy.tastesync.model.dao.RegionDao;
import com.ssafy.tastesync.model.dto.AttractionSyncLog;
import com.ssafy.tastesync.model.dto.enums.SyncStatus;
import com.ssafy.tastesync.model.dto.response.AttractionSyncResponse;
import com.ssafy.tastesync.model.service.sync.AttractionSyncWriter;
import com.ssafy.tastesync.model.service.sync.SyncCount;
import com.ssafy.tastesync.model.service.sync.TagClassifier;
import com.ssafy.tastesync.model.service.tourapi.TourApiClient;
import com.ssafy.tastesync.model.service.tourapi.TourApiItem;
import com.ssafy.tastesync.model.service.tourapi.TourApiPage;

/** 교류도 4-16 순서와 실패 기록. */
@ExtendWith(MockitoExtension.class)
class BasicAttractionSyncServiceTest {

    private static final int JEJU = 39;
    private static final long ADMIN = 1L;

    @Mock
    private TourApiClient tourApiClient;
    @Mock
    private AttractionSyncWriter syncWriter;
    @Mock
    private AttractionSyncLogDao syncLogDao;
    @Mock
    private RegionDao regionDao;
    @Mock
    private TagClassifier tagClassifier;
    @InjectMocks
    private BasicAttractionSyncService service;

    private static TourApiItem item(int contentId) {
        return new TourApiItem(contentId, 12, "장소", null, null, null, null, 39, 4, null, null, null, true, null);
    }

    private void givenRunnable() {
        given(regionDao.existsSido(JEJU)).willReturn(true);
        given(syncLogDao.existsRunning(JEJU, BasicAttractionSyncService.STALE_MINUTES)).willReturn(false);
        willAnswer(invocation -> {
            invocation.<AttractionSyncLog>getArgument(0).setSyncId(7L);
            return 1;
        }).given(syncLogDao).insert(any());
    }

    private AttractionSyncLog finishedLog() {
        ArgumentCaptor<AttractionSyncLog> captor = ArgumentCaptor.forClass(AttractionSyncLog.class);
        verify(syncLogDao).finish(captor.capture());
        return captor.getValue();
    }

    @Test
    void sync_pagesUntilNoMore_sinceLastSuccess_thenSuccess() {
        givenRunnable();
        LocalDateTime lastSuccess = LocalDateTime.of(2026, 12, 16, 4, 0);
        given(syncLogDao.findLastSuccessAt(JEJU)).willReturn(lastSuccess);
        given(tourApiClient.fetchSyncList(JEJU, lastSuccess, 1))
                .willReturn(new TourApiPage(List.of(item(1), item(2)), 1, 300, true));
        given(tourApiClient.fetchSyncList(JEJU, lastSuccess, 2))
                .willReturn(new TourApiPage(List.of(item(3)), 2, 300, false));
        given(syncWriter.writePage(any())).willReturn(new SyncCount(2, 1, 1, 0), new SyncCount(1, 0, 0, 1));

        AttractionSyncResponse response = service.sync(JEJU, false, ADMIN);

        InOrder order = inOrder(syncLogDao, tagClassifier, tourApiClient, syncWriter);
        order.verify(syncLogDao).existsRunning(JEJU, BasicAttractionSyncService.STALE_MINUTES);
        order.verify(syncLogDao).insert(any());
        order.verify(syncLogDao).findLastSuccessAt(JEJU);
        order.verify(tagClassifier).loadRules();
        order.verify(tourApiClient).fetchSyncList(JEJU, lastSuccess, 1);
        order.verify(syncWriter).writePage(any());
        order.verify(tourApiClient).fetchSyncList(JEJU, lastSuccess, 2);
        order.verify(syncLogDao).finish(any());
        assertThat(response).isEqualTo(new AttractionSyncResponse(7L, JEJU, SyncStatus.SUCCESS, 3, 1, 1, 1));
        AttractionSyncLog log = finishedLog();
        assertThat(log.getRequestedBy()).isEqualTo(ADMIN);
        assertThat(log.getFinishedAt()).isNotNull();
        assertThat(log.getErrorMessage()).isNull();
    }

    @Test
    void fullSync_ignoresLastSuccess() {
        givenRunnable();
        given(tourApiClient.fetchSyncList(JEJU, null, 1)).willReturn(TourApiPage.empty(1));

        AttractionSyncResponse response = service.sync(JEJU, true, null);

        verify(syncLogDao, never()).findLastSuccessAt(any());
        verify(syncWriter, never()).writePage(any());
        assertThat(response.status()).isEqualTo(SyncStatus.SUCCESS);
        assertThat(finishedLog().getRequestedBy()).isNull();
    }

    @Test
    void unknownSido_isG002_withoutLog() {
        given(regionDao.existsSido(99)).willReturn(false);

        assertThatThrownBy(() -> service.sync(99, false, ADMIN))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getResCode()).isEqualTo(ResCode.G002));
        verifyNoInteractions(syncLogDao, tourApiClient);
    }

    @Test
    void running_isG004_withoutNewLog() {
        given(regionDao.existsSido(JEJU)).willReturn(true);
        given(syncLogDao.existsRunning(JEJU, BasicAttractionSyncService.STALE_MINUTES)).willReturn(true);

        assertThatThrownBy(() -> service.sync(JEJU, false, ADMIN))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getResCode()).isEqualTo(ResCode.G004));
        verify(syncLogDao).failStale(eq(BasicAttractionSyncService.STALE_MINUTES), anyString());
        verify(syncLogDao, never()).insert(any());
        verifyNoInteractions(tourApiClient);
    }

    @Test
    void tourApiFailureOnPage2_keepsPage1_recordsFailed_andRethrowsG003() {
        givenRunnable();
        given(tourApiClient.fetchSyncList(JEJU, null, 1)).willReturn(new TourApiPage(List.of(item(1)), 1, 300, true));
        given(tourApiClient.fetchSyncList(JEJU, null, 2))
                .willThrow(new BusinessException(ResCode.G003, "areaBasedSyncList2 오류 응답 (reasonCode 22)"));
        given(syncWriter.writePage(any())).willReturn(new SyncCount(1, 1, 0, 0));

        assertThatThrownBy(() -> service.sync(JEJU, false, ADMIN))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getResCode()).isEqualTo(ResCode.G003));

        AttractionSyncLog log = finishedLog();
        assertThat(log.getStatus()).isEqualTo(SyncStatus.FAILED);
        assertThat(log.getInsertedCount()).isEqualTo(1);
        assertThat(log.getErrorMessage()).contains("관광공사", "22");
    }

    @Test
    void unexpectedError_recordsTypeOnly() {
        givenRunnable();
        given(tourApiClient.fetchSyncList(JEJU, null, 1)).willThrow(new IllegalStateException("secret detail"));

        assertThatThrownBy(() -> service.sync(JEJU, false, ADMIN)).isInstanceOf(IllegalStateException.class);
        assertThat(finishedLog().getErrorMessage()).contains("IllegalStateException").doesNotContain("secret");
    }

    @Test
    void getRecentLogs_failsStaleFirst() {
        AttractionSyncLog log = new AttractionSyncLog();
        log.setSyncId(1L);
        log.setStatus(SyncStatus.SUCCESS);
        given(syncLogDao.findRecent(20)).willReturn(List.of(log));

        assertThat(service.getRecentLogs(20)).hasSize(1);
        InOrder order = inOrder(syncLogDao);
        order.verify(syncLogDao).failStale(eq(BasicAttractionSyncService.STALE_MINUTES), anyString());
        order.verify(syncLogDao).findRecent(anyInt());
    }

    @Test
    void sync_hasNoTransaction() throws NoSuchMethodException {
        assertThat(BasicAttractionSyncService.class
                .getMethod("sync", Integer.class, boolean.class, Long.class)
                .isAnnotationPresent(Transactional.class)).isFalse();
    }
}
