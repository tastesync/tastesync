package com.ssafy.tastesync.model.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.PageResponse;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.model.dao.AttractionDao;
import com.ssafy.tastesync.model.dao.RegionDao;
import com.ssafy.tastesync.model.dto.Attraction;
import com.ssafy.tastesync.model.dto.request.AttractionSearchRequest;
import com.ssafy.tastesync.model.dto.response.AttractionDetailResponse;
import com.ssafy.tastesync.model.dto.response.AttractionReference;
import com.ssafy.tastesync.model.dto.response.AttractionSummaryResponse;
import com.ssafy.tastesync.model.service.tourapi.TourApiClient;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 관광지 조회 (설계 3.9, 4.15). 소개를 채울 때 외부 API 를 부르므로 클래스에 트랜잭션을 걸지 않는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BasicAttractionService implements AttractionService {

    static final int DEFAULT_PAGE_SIZE = 20;
    static final int MAX_PAGE_SIZE = 50;

    private final AttractionDao attractionDao;
    private final RegionDao regionDao;
    private final TourApiClient tourApiClient;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AttractionSummaryResponse> search(AttractionSearchRequest condition) {
        checkRegion(condition.sidoCode(), condition.gugunCode());
        int page = condition.page() == null || condition.page() < 1 ? 1 : condition.page();
        int size = condition.size() == null || condition.size() < 1
                ? DEFAULT_PAGE_SIZE : Math.min(condition.size(), MAX_PAGE_SIZE);
        long offset = (long) (page - 1) * size;
        if (offset > Integer.MAX_VALUE) {
            throw new BusinessException(ResCode.C001);
        }
        String keyword = condition.keyword() == null || condition.keyword().isBlank() ? null : condition.keyword().trim();
        AttractionSearchRequest normalized = new AttractionSearchRequest(condition.sidoCode(), condition.gugunCode(),
                condition.contentTypeId(), keyword, page, size);

        List<AttractionSummaryResponse> items = attractionDao.findPage(normalized, (int) offset).stream()
                .map(AttractionSummaryResponse::from)
                .toList();
        return PageResponse.of(items, page, size, attractionDao.count(normalized));
    }

    @Override
    public AttractionDetailResponse getDetail(Long attractionNo) {
        Attraction attraction = requireAttraction(attractionNo);
        if (isBlank(attraction.getOverview()) && attraction.getContentId() != null) {
            fillOverview(attraction);
        }
        return AttractionDetailResponse.from(attraction);
    }

    @Override
    public AttractionReference getReference(Long attractionNo) {
        return AttractionReference.from(requireAttraction(attractionNo));
    }

    /**
     * 구군 코드만 오거나 없는 지역 코드면 G002 (설계 4.15).
     * 시도는 필수다. 키워드 검색이 LIKE 라 인덱스를 못 쓰기 때문이다 (개발사이클 F02). 시도가 없으면 C001.
     */
    private void checkRegion(Integer sidoCode, Integer gugunCode) {
        if (sidoCode == null) {
            throw new BusinessException(gugunCode == null ? ResCode.C001 : ResCode.G002);
        }
        if (!regionDao.existsSido(sidoCode)) {
            throw new BusinessException(ResCode.G002);
        }
        if (gugunCode != null && !regionDao.existsGugun(sidoCode, gugunCode)) {
            throw new BusinessException(ResCode.G002);
        }
    }

    private Attraction requireAttraction(Long attractionNo) {
        Attraction attraction = attractionDao.findByNo(attractionNo);
        if (attraction == null) {
            throw new BusinessException(ResCode.G001);
        }
        return attraction;
    }

    /** 관광공사에서 소개를 받아 저장한다. 실패해도 오류를 내지 않고 소개 없이 응답한다 (설계 3.9). */
    private void fillOverview(Attraction attraction) {
        try {
            String overview = tourApiClient.fetchOverview(attraction.getContentId());
            if (!isBlank(overview)) {
                attractionDao.updateOverview(attraction.getAttractionNo(), overview);
                attraction.setOverview(overview);
            }
        } catch (RuntimeException e) {
            log.warn("관광지 소개를 받지 못했습니다. attractionNo={}, contentId={}: {}",
                    attraction.getAttractionNo(), attraction.getContentId(), e.getMessage());
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
