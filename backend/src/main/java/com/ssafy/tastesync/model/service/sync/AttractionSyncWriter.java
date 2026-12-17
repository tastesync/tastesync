package com.ssafy.tastesync.model.service.sync;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.tastesync.model.dao.AttractionDao;
import com.ssafy.tastesync.model.dao.RegionDao;
import com.ssafy.tastesync.model.dto.Attraction;
import com.ssafy.tastesync.model.dto.ContentType;
import com.ssafy.tastesync.model.dto.enums.InterestTag;
import com.ssafy.tastesync.model.service.tourapi.TourApiItem;

import lombok.RequiredArgsConstructor;

/**
 * 동기화 목록 한 페이지를 한 트랜잭션으로 저장한다 (설계 그림 3-17, 교류도 4-16 8~11).
 * <ul>
 *   <li>표출 중단(showflag=0), 모르는 유형, content_id·이름이 없는 건은 건너뛴다.</li>
 *   <li>지역은 응답의 areacode·sigungucode 를 쓴다. guguns 에 있으면 맞는 것으로 본다.</li>
 *   <li>content_id 가 있으면 갱신한다. 응답 지역이 없거나 맞지 않으면 지역만 그대로 둔다 (7일차 안건 Q2).</li>
 *   <li>content_id 가 없으면 추가한다. 이때 지역이 없거나 맞지 않으면 건너뛴다 (명세 F14).</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class AttractionSyncWriter {

    private static final int TITLE_MAX = 100;
    private static final int ADDRESS_MAX = 200;
    private static final int IMAGE_MAX = 255;

    private final AttractionDao attractionDao;
    private final RegionDao regionDao;
    private final TagClassifier tagClassifier;

    @Transactional
    public SyncCount writePage(List<TourApiItem> items) {
        Set<Integer> contentTypes = regionDao.findContentTypes().stream()
                .map(ContentType::getContentTypeId)
                .collect(Collectors.toSet());
        LocalDateTime now = LocalDateTime.now();
        int inserted = 0;
        int updated = 0;
        int skipped = 0;
        for (TourApiItem item : items) {
            if (!item.showFlag() || item.contentId() == null || item.title() == null
                    || !contentTypes.contains(item.contentTypeId())) {
                skipped++;
                continue;
            }
            boolean regionValid = item.areaCode() != null && item.sigunguCode() != null
                    && regionDao.existsGugun(item.areaCode(), item.sigunguCode());
            Attraction attraction = toAttraction(item, regionValid, now);
            if (attractionDao.findByContentId(item.contentId()) != null) {
                attractionDao.updateFromApi(attraction);
                updated++;
            } else if (regionValid) {
                attractionDao.insertFromApi(attraction);
                inserted++;
            } else {
                skipped++;
            }
        }
        return new SyncCount(items.size(), inserted, updated, skipped);
    }

    private Attraction toAttraction(TourApiItem item, boolean regionValid, LocalDateTime now) {
        List<InterestTag> tags = tagClassifier.classify(item.lclsSystm1(), item.lclsSystm2(), item.lclsSystm3());
        Attraction attraction = new Attraction();
        attraction.setContentId(item.contentId());
        attraction.setTitle(cut(item.title(), TITLE_MAX));
        attraction.setContentTypeId(item.contentTypeId());
        if (regionValid) {
            attraction.setSidoCode(item.areaCode());
            attraction.setGugunCode(item.sigunguCode());
        }
        attraction.setAddress(cut(item.address(), ADDRESS_MAX));
        attraction.setLatitude(item.latitude());
        attraction.setLongitude(item.longitude());
        // 잘린 URL 은 쓸 수 없으므로 너무 길면 넣지 않는다.
        attraction.setFirstImage1(item.firstImage() != null && item.firstImage().length() > IMAGE_MAX ? null : item.firstImage());
        attraction.setLclsSystm1(item.lclsSystm1());
        attraction.setLclsSystm2(item.lclsSystm2());
        attraction.setLclsSystm3(item.lclsSystm3());
        attraction.setInterestTags(tags.isEmpty() ? null : tags.stream().map(Enum::name).collect(Collectors.joining(",")));
        attraction.setSyncedAt(now);
        return attraction;
    }

    private static String cut(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
