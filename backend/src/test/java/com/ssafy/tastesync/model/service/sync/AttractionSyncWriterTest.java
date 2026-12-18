package com.ssafy.tastesync.model.service.sync;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.tastesync.model.dao.AttractionDao;
import com.ssafy.tastesync.model.dao.RegionDao;
import com.ssafy.tastesync.model.dto.Attraction;
import com.ssafy.tastesync.model.dto.ContentType;
import com.ssafy.tastesync.model.dto.enums.InterestTag;
import com.ssafy.tastesync.model.service.tourapi.TourApiItem;

/** 페이지 저장 규칙 (설계 3.10 AttractionSyncWriter, 7일차 안건 Q2). */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AttractionSyncWriterTest {

    @Mock
    private AttractionDao attractionDao;
    @Mock
    private RegionDao regionDao;
    @Mock
    private TagClassifier tagClassifier;
    @InjectMocks
    private AttractionSyncWriter writer;

    @BeforeEach
    void setUp() {
        ContentType spot = new ContentType();
        spot.setContentTypeId(12);
        given(regionDao.findContentTypes()).willReturn(List.of(spot));
        given(regionDao.existsGugun(39, 4)).willReturn(true);
        given(tagClassifier.classify(any(), any(), any())).willReturn(List.of(InterestTag.SEA));
    }

    private static TourApiItem item(int contentId, Integer type, Integer area, Integer sigungu, boolean show) {
        return new TourApiItem(contentId, type, "장소" + contentId, "제주시", new BigDecimal("33.4"), new BigDecimal("126.5"),
                "http://img", area, sigungu, "NA", "NA02", "NA020900", show, LocalDateTime.of(2026, 12, 16, 10, 0));
    }

    @Test
    void newItemWithValidRegion_isInsertedAsAuto() {
        SyncCount count = writer.writePage(List.of(item(101, 12, 39, 4, true)));

        ArgumentCaptor<Attraction> captor = ArgumentCaptor.forClass(Attraction.class);
        verify(attractionDao).insertFromApi(captor.capture());
        Attraction saved = captor.getValue();
        assertThat(saved.getContentId()).isEqualTo(101);
        assertThat(saved.getSidoCode()).isEqualTo(39);
        assertThat(saved.getGugunCode()).isEqualTo(4);
        assertThat(saved.getFirstImage1()).isEqualTo("http://img");
        assertThat(saved.getInterestTags()).isEqualTo("SEA");
        assertThat(saved.getSyncedAt()).isNotNull();
        assertThat(count).isEqualTo(new SyncCount(1, 1, 0, 0));
    }

    @Test
    void existingItem_isUpdated_andRegionKeptWhenMissing() {
        given(attractionDao.findByContentId(101)).willReturn(new Attraction());

        SyncCount count = writer.writePage(List.of(item(101, 12, null, null, true)));

        ArgumentCaptor<Attraction> captor = ArgumentCaptor.forClass(Attraction.class);
        verify(attractionDao).updateFromApi(captor.capture());
        assertThat(captor.getValue().getSidoCode()).isNull();
        assertThat(captor.getValue().getGugunCode()).isNull();
        assertThat(count).isEqualTo(new SyncCount(1, 0, 1, 0));
    }

    @Test
    void newItemWithoutValidRegion_isSkipped() {
        given(regionDao.existsGugun(39, 99)).willReturn(false);

        SyncCount count = writer.writePage(List.of(item(101, 12, null, null, true), item(102, 12, 39, 99, true)));

        verify(attractionDao, never()).insertFromApi(any());
        assertThat(count).isEqualTo(new SyncCount(2, 0, 0, 2));
    }

    @Test
    void hiddenOrUnknownType_isSkippedWithoutLookup() {
        SyncCount count = writer.writePage(List.of(item(101, 12, 39, 4, false), item(102, 99, 39, 4, true)));

        verify(attractionDao, never()).findByContentId(anyInt());
        verify(attractionDao, never()).insertFromApi(any());
        verify(attractionDao, never()).updateFromApi(any());
        assertThat(count).isEqualTo(new SyncCount(2, 0, 0, 2));
    }

    @Test
    void noMatchingTag_savesNullTags() {
        given(tagClassifier.classify(any(), any(), any())).willReturn(List.of());

        writer.writePage(List.of(item(101, 12, 39, 4, true)));

        ArgumentCaptor<Attraction> captor = ArgumentCaptor.forClass(Attraction.class);
        verify(attractionDao).insertFromApi(captor.capture());
        assertThat(captor.getValue().getInterestTags()).isNull();
    }

    @Test
    void writePage_isOneTransaction() throws NoSuchMethodException {
        assertThat(AttractionSyncWriter.class.getMethod("writePage", List.class).isAnnotationPresent(Transactional.class))
                .isTrue();
    }
}
