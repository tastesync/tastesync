package com.ssafy.tastesync.model.dao;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.tastesync.model.dto.Attraction;
import com.ssafy.tastesync.model.dto.ContentType;
import com.ssafy.tastesync.model.dto.request.AttractionSearchRequest;
import com.ssafy.tastesync.model.dto.Gugun;
import com.ssafy.tastesync.model.dto.Sido;

/**
 * 로컬 MySQL tastesync_test DB 에서 관광지·지역·유형 Mapper XML 을 확인한다. 각 테스트는 롤백된다.
 * 기준 코드는 INSERT IGNORE 로 넣고, 관광지는 이름 앞에 PREFIX 를 붙여 다른 데이터와 섞이지 않게 키워드로 거른다.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AttractionDaoIntegrationTest {

    private static final int SIDO = 39;
    private static final int GUGUN_A = 9901;
    private static final int GUGUN_B = 9902;
    private static final int TYPE_SPOT = 12;
    private static final int TYPE_FOOD = 39;
    private static final String PREFIX = "DAOTEST";

    @Autowired
    private AttractionDao attractionDao;
    @Autowired
    private RegionDao regionDao;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private long spotA1;
    private long spotA2;
    private long foodB;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("INSERT IGNORE INTO sidos (sido_code, sido_name) VALUES (?, ?)", SIDO, "제주도");
        jdbcTemplate.update("INSERT IGNORE INTO guguns (sido_code, gugun_code, gugun_name) VALUES (?, ?, ?)", SIDO, GUGUN_A, "테스트구A");
        jdbcTemplate.update("INSERT IGNORE INTO guguns (sido_code, gugun_code, gugun_name) VALUES (?, ?, ?)", SIDO, GUGUN_B, "테스트구B");
        jdbcTemplate.update("INSERT IGNORE INTO content_types (content_type_id, content_type_name) VALUES (?, ?)", TYPE_SPOT, "관광지");
        jdbcTemplate.update("INSERT IGNORE INTO content_types (content_type_id, content_type_name) VALUES (?, ?)", TYPE_FOOD, "음식점");

        spotA1 = insertAttraction(PREFIX + " 성산 일출봉", TYPE_SPOT, GUGUN_A, null, "NATURE,SEA", 90);
        spotA2 = insertAttraction(PREFIX + " 우도", TYPE_SPOT, GUGUN_A, "이미 있는 소개", null, null);
        foodB = insertAttraction(PREFIX + " 흑돼지 거리", TYPE_FOOD, GUGUN_B, null, "RESTAURANT", 60);
    }

    @Test
    void findPage_filtersByRegionTypeAndKeyword() {
        assertThat(attractionDao.findPage(cond(SIDO, null, null, PREFIX, 10), 0))
                .extracting(Attraction::getAttractionNo).containsExactly(spotA1, spotA2, foodB);
        assertThat(attractionDao.findPage(cond(SIDO, GUGUN_A, null, PREFIX, 10), 0))
                .extracting(Attraction::getAttractionNo).containsExactly(spotA1, spotA2);
        assertThat(attractionDao.findPage(cond(SIDO, null, TYPE_FOOD, PREFIX, 10), 0))
                .extracting(Attraction::getAttractionNo).containsExactly(foodB);
        assertThat(attractionDao.findPage(cond(SIDO, GUGUN_A, TYPE_SPOT, PREFIX + " 우", 10), 0))
                .extracting(Attraction::getAttractionNo).containsExactly(spotA2);
        assertThat(attractionDao.findPage(cond(SIDO, GUGUN_B, TYPE_SPOT, PREFIX, 10), 0)).isEmpty();
    }

    @Test
    void findPage_offsetAndLimit_countMatchesSameConditions() {
        assertThat(attractionDao.findPage(cond(SIDO, null, null, PREFIX, 1), 1))
                .extracting(Attraction::getAttractionNo).containsExactly(spotA2);
        assertThat(attractionDao.findPage(cond(SIDO, null, null, PREFIX, 10), 3)).isEmpty();

        assertThat(attractionDao.count(cond(SIDO, null, null, PREFIX, 10))).isEqualTo(3);
        assertThat(attractionDao.count(cond(SIDO, GUGUN_A, null, PREFIX, 10))).isEqualTo(2);
        assertThat(attractionDao.count(cond(SIDO, null, TYPE_FOOD, PREFIX, 10))).isEqualTo(1);
        assertThat(attractionDao.count(cond(SIDO, GUGUN_B, TYPE_SPOT, PREFIX, 10))).isZero();
    }

    @Test
    void findPage_keywordIsBoundNotInjected() {
        assertThat(attractionDao.findPage(cond(SIDO, null, null, "' OR '1'='1", 10), 0)).isEmpty();
        assertThat(attractionDao.count(cond(SIDO, null, null, "' OR '1'='1", 10))).isZero();
    }

    @Test
    void findByNo_mapsColumns_missingIsNull() {
        Attraction found = attractionDao.findByNo(spotA1);
        assertThat(found.getTitle()).isEqualTo(PREFIX + " 성산 일출봉");
        assertThat(found.getSidoCode()).isEqualTo(SIDO);
        assertThat(found.getGugunCode()).isEqualTo(GUGUN_A);
        assertThat(found.getContentTypeId()).isEqualTo(TYPE_SPOT);
        assertThat(found.getLatitude()).isNotNull();
        assertThat(found.getInterestTags()).isEqualTo("NATURE,SEA");
        assertThat(found.getDefaultStayMinutes()).isEqualTo(90);
        assertThat(found.getEstimatedCost()).isEqualTo(5000);

        assertThat(attractionDao.findByNo(-1L)).isNull();
    }

    @Test
    void updateOverview_onlyFillsEmpty() {
        assertThat(attractionDao.updateOverview(spotA1, "새 소개")).isEqualTo(1);
        assertThat(attractionDao.findByNo(spotA1).getOverview()).isEqualTo("새 소개");

        assertThat(attractionDao.updateOverview(spotA2, "덮어쓰기")).isZero();
        assertThat(attractionDao.findByNo(spotA2).getOverview()).isEqualTo("이미 있는 소개");
    }

    @Test
    void findTagged_onlyRowsWithStayAndTags() {
        assertThat(attractionDao.findTagged(SIDO))
                .extracting(Attraction::getAttractionNo)
                .contains(spotA1, foodB)
                .doesNotContain(spotA2);
    }

    @Test
    void regionAndContentType_listsAndExists() {
        assertThat(regionDao.findSidos()).extracting(Sido::getSidoCode).contains(SIDO);
        List<Gugun> guguns = regionDao.findGuguns(SIDO);
        assertThat(guguns).extracting(Gugun::getGugunCode).contains(GUGUN_A, GUGUN_B);
        assertThat(guguns).extracting(Gugun::getGugunCode).isSorted();
        assertThat(regionDao.findGuguns(-1)).isEmpty();

        assertThat(regionDao.existsSido(SIDO)).isTrue();
        assertThat(regionDao.existsSido(-1)).isFalse();
        assertThat(regionDao.existsGugun(SIDO, GUGUN_A)).isTrue();
        assertThat(regionDao.existsGugun(SIDO, -1)).isFalse();

        assertThat(regionDao.findContentTypes()).extracting(ContentType::getContentTypeId)
                .contains(TYPE_SPOT, TYPE_FOOD).isSorted();
    }

    private static AttractionSearchRequest cond(Integer sido, Integer gugun, Integer type, String keyword, int size) {
        return new AttractionSearchRequest(sido, gugun, type, keyword, 1, size);
    }

    private long insertAttraction(String title, int typeId, int gugunCode, String overview, String tags, Integer stay) {
        jdbcTemplate.update("""
                INSERT INTO attractions (title, content_type_id, sido_code, gugun_code, address, latitude, longitude,
                                         overview, interest_tags, default_stay_minutes, estimated_cost)
                VALUES (?, ?, ?, ?, '제주특별자치도', 33.45, 126.56, ?, ?, ?, 5000)
                """, title, typeId, SIDO, gugunCode, overview, tags, stay);
        return jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
    }
}
