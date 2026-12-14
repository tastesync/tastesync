package com.ssafy.tastesync.model.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.PageResponse;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.model.dao.AttractionDao;
import com.ssafy.tastesync.model.dao.RegionDao;
import com.ssafy.tastesync.model.dto.Attraction;
import com.ssafy.tastesync.model.dto.enums.InterestTag;
import com.ssafy.tastesync.model.dto.request.AttractionSearchRequest;
import com.ssafy.tastesync.model.dto.response.AttractionDetailResponse;
import com.ssafy.tastesync.model.dto.response.AttractionReference;
import com.ssafy.tastesync.model.dto.response.AttractionSummaryResponse;
import com.ssafy.tastesync.model.service.tourapi.TourApiClient;

@ExtendWith(MockitoExtension.class)
class BasicAttractionServiceTest {

    private static final int JEJU = 39;
    private static final int JEJU_CITY = 4;
    private static final Long NO = 125266L;

    @Mock
    private AttractionDao attractionDao;
    @Mock
    private RegionDao regionDao;
    @Mock
    private TourApiClient tourApiClient;

    @InjectMocks
    private BasicAttractionService attractionService;

    // ---------- 검색 ----------

    @Test
    void search_noSidoNoGugun_throwsC001() {
        assertCode(() -> attractionService.search(request(null, null, null, null, null, null)), ResCode.C001);
        verifyNoInteractions(attractionDao);
    }

    @Test
    void search_gugunWithoutSido_throwsG002() {
        assertCode(() -> attractionService.search(request(null, JEJU_CITY, null, null, null, null)), ResCode.G002);
    }

    @Test
    void search_unknownSido_throwsG002() {
        given(regionDao.existsSido(99)).willReturn(false);

        assertCode(() -> attractionService.search(request(99, null, null, null, null, null)), ResCode.G002);
    }

    @Test
    void search_gugunNotInSido_throwsG002() {
        given(regionDao.existsSido(JEJU)).willReturn(true);
        given(regionDao.existsGugun(JEJU, 99)).willReturn(false);

        assertCode(() -> attractionService.search(request(JEJU, 99, null, null, null, null)), ResCode.G002);
    }

    @Test
    void search_missingPageAndSize_page1Size20() {
        givenJeju();
        AttractionSearchRequest normalized = request(JEJU, null, null, null, 1, 20);
        given(attractionDao.findPage(normalized, 0)).willReturn(List.of(attraction()));
        given(attractionDao.count(normalized)).willReturn(2323L);

        PageResponse<AttractionSummaryResponse> page = attractionService.search(request(JEJU, null, null, null, null, null));

        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(20);
        assertThat(page.totalCount()).isEqualTo(2323L);
        assertThat(page.items()).extracting(AttractionSummaryResponse::firstImage1)
                .containsExactly("http://tong.visitkorea.or.kr/a.jpg");
    }

    @Test
    void search_pageAndSizeBelow1_page1Size20() {
        givenJeju();
        AttractionSearchRequest normalized = request(JEJU, null, null, null, 1, 20);
        given(attractionDao.findPage(normalized, 0)).willReturn(List.of());

        PageResponse<AttractionSummaryResponse> page = attractionService.search(request(JEJU, null, null, null, 0, -5));

        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(20);
    }

    @Test
    void search_sizeOver50_limitsTo50AndUsesOffset_trimsKeyword() {
        givenJeju();
        given(regionDao.existsGugun(JEJU, JEJU_CITY)).willReturn(true);
        AttractionSearchRequest normalized = request(JEJU, JEJU_CITY, 12, "오름", 3, 50);
        given(attractionDao.findPage(normalized, 100)).willReturn(List.of());
        given(attractionDao.count(normalized)).willReturn(0L);

        PageResponse<AttractionSummaryResponse> page =
                attractionService.search(request(JEJU, JEJU_CITY, 12, "  오름 ", 3, 100));

        assertThat(page.size()).isEqualTo(50);
        assertThat(page.page()).isEqualTo(3);
    }

    @Test
    void search_blankKeyword_ignored() {
        givenJeju();
        AttractionSearchRequest normalized = request(JEJU, null, null, null, 1, 20);
        given(attractionDao.findPage(normalized, 0)).willReturn(List.of());

        attractionService.search(request(JEJU, null, null, "   ", 1, 20));

        verify(attractionDao).count(normalized);
    }

    @Test
    void search_hugePage_throwsC001() {
        givenJeju();

        assertCode(() -> attractionService.search(request(JEJU, null, null, null, Integer.MAX_VALUE, 50)), ResCode.C001);
        verify(attractionDao, never()).findPage(any(), anyInt());
    }

    // ---------- 상세 ----------

    @Test
    void getDetail_missing_throwsG001() {
        assertCode(() -> attractionService.getDetail(NO), ResCode.G001);
    }

    @Test
    void getDetail_pilot_returnsTagsStayAndCost() {
        Attraction a = attraction();
        a.setOverview("오름 소개");
        a.setInterestTags("NATURE,NIGHT_VIEW");
        a.setDefaultStayMinutes(90);
        a.setEstimatedCost(0);
        given(attractionDao.findByNo(NO)).willReturn(a);

        AttractionDetailResponse detail = attractionService.getDetail(NO);

        assertThat(detail.interestTags()).containsExactly(InterestTag.NATURE, InterestTag.NIGHT_VIEW);
        assertThat(detail.defaultStayMinutes()).isEqualTo(90);
        assertThat(detail.estimatedCost()).isZero();
        assertThat(detail.overview()).isEqualTo("오름 소개");
        verifyNoInteractions(tourApiClient);
    }

    @Test
    void getDetail_outsidePilot_stayAndCostNull() {
        Attraction a = attraction();
        a.setSidoCode(1);
        a.setOverview("서울 소개");
        given(attractionDao.findByNo(NO)).willReturn(a);

        AttractionDetailResponse detail = attractionService.getDetail(NO);

        assertThat(detail.defaultStayMinutes()).isNull();
        assertThat(detail.estimatedCost()).isNull();
        assertThat(detail.interestTags()).isEmpty();
    }

    @Test
    void getDetail_noOverview_fetchesAndSaves() {
        given(attractionDao.findByNo(NO)).willReturn(attraction());
        given(tourApiClient.fetchOverview(1001)).willReturn("받은 소개");

        AttractionDetailResponse detail = attractionService.getDetail(NO);

        assertThat(detail.overview()).isEqualTo("받은 소개");
        verify(attractionDao).updateOverview(NO, "받은 소개");
    }

    @Test
    void getDetail_overviewFetchFails_returnsWithoutOverview() {
        given(attractionDao.findByNo(NO)).willReturn(attraction());
        given(tourApiClient.fetchOverview(1001)).willThrow(new IllegalStateException("timeout"));

        AttractionDetailResponse detail = attractionService.getDetail(NO);

        assertThat(detail.overview()).isNull();
        verify(attractionDao, never()).updateOverview(any(), any());
    }

    @Test
    void getDetail_overviewEmptyFromApi_notSaved() {
        given(attractionDao.findByNo(NO)).willReturn(attraction());
        given(tourApiClient.fetchOverview(1001)).willReturn(null);

        assertThat(attractionService.getDetail(NO).overview()).isNull();
        verify(attractionDao, never()).updateOverview(any(), any());
    }

    @Test
    void getDetail_noContentId_doesNotCallApi() {
        Attraction a = attraction();
        a.setContentId(null);
        given(attractionDao.findByNo(NO)).willReturn(a);

        attractionService.getDetail(NO);

        verifyNoInteractions(tourApiClient);
    }

    // ---------- A 제공 ----------

    @Test
    void getReference_returnsPlaceFieldsFromDb() {
        Attraction a = attraction();
        a.setDefaultStayMinutes(90);
        a.setEstimatedCost(5000);
        given(attractionDao.findByNo(NO)).willReturn(a);

        AttractionReference ref = attractionService.getReference(NO);

        assertThat(ref.placeName()).isEqualTo("새별오름");
        assertThat(ref.address()).isEqualTo("제주특별자치도 제주시 애월읍");
        assertThat(ref.latitude()).isEqualByComparingTo("33.36");
        assertThat(ref.defaultStayMinutes()).isEqualTo(90);
        assertThat(ref.estimatedCost()).isEqualTo(5000L);
    }

    @Test
    void getReference_missing_throwsG001() {
        assertCode(() -> attractionService.getReference(NO), ResCode.G001);
    }

    private void givenJeju() {
        given(regionDao.existsSido(JEJU)).willReturn(true);
    }

    private static AttractionSearchRequest request(Integer sido, Integer gugun, Integer type, String keyword,
                                                   Integer page, Integer size) {
        return new AttractionSearchRequest(sido, gugun, type, keyword, page, size);
    }

    private static Attraction attraction() {
        Attraction a = new Attraction();
        a.setAttractionNo(NO);
        a.setContentId(1001);
        a.setTitle("새별오름");
        a.setContentTypeId(12);
        a.setSidoCode(JEJU);
        a.setGugunCode(JEJU_CITY);
        a.setAddress("제주특별자치도 제주시 애월읍");
        a.setLatitude(new BigDecimal("33.36"));
        a.setLongitude(new BigDecimal("126.35"));
        a.setFirstImage1("http://tong.visitkorea.or.kr/a.jpg");
        return a;
    }

    private static void assertCode(Runnable call, ResCode code) {
        assertThatThrownBy(call::run).isInstanceOf(BusinessException.class)
                .extracting("resCode").isEqualTo(code);
    }
}
