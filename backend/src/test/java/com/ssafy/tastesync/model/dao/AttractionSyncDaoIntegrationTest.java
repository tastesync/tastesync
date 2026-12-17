package com.ssafy.tastesync.model.dao;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.tastesync.model.dto.Attraction;
import com.ssafy.tastesync.model.dto.AttractionSyncLog;
import com.ssafy.tastesync.model.dto.enums.SyncStatus;

/**
 * F14 Mapper XML 을 tastesync_test DB 에서 확인한다. 각 테스트는 롤백된다.
 * 관광지는 content_id 를 9억대로 써서 다른 데이터와 섞이지 않게 한다.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AttractionSyncDaoIntegrationTest {

    private static final int SIDO = 39;
    private static final int GUGUN = 9901;
    private static final int GUGUN_OTHER = 9902;
    private static final int TYPE = 12;
    private static final int CONTENT_MANUAL = 900_000_001;
    private static final int CONTENT_AUTO = 900_000_002;

    @Autowired
    private AttractionDao attractionDao;
    @Autowired
    private AttractionSyncLogDao syncLogDao;
    @Autowired
    private InterestTagMappingDao interestTagMappingDao;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("INSERT IGNORE INTO sidos (sido_code, sido_name) VALUES (?, ?)", SIDO, "제주도");
        jdbcTemplate.update("INSERT IGNORE INTO guguns (sido_code, gugun_code, gugun_name) VALUES (?, ?, ?)", SIDO, GUGUN, "테스트구A");
        jdbcTemplate.update("INSERT IGNORE INTO guguns (sido_code, gugun_code, gugun_name) VALUES (?, ?, ?)", SIDO, GUGUN_OTHER, "테스트구B");
        jdbcTemplate.update("INSERT IGNORE INTO content_types (content_type_id, content_type_name) VALUES (?, ?)", TYPE, "관광지");
        jdbcTemplate.update("DELETE FROM attractions WHERE content_id IN (?, ?)", CONTENT_MANUAL, CONTENT_AUTO);
        jdbcTemplate.update("""
                INSERT INTO attractions (content_id, title, content_type_id, sido_code, gugun_code, overview,
                                         interest_tags, tag_source, default_stay_minutes, estimated_cost)
                VALUES (?, '시범 장소', ?, ?, ?, '소개', 'NATURE', 'MANUAL', 90, 0)""", CONTENT_MANUAL, TYPE, SIDO, GUGUN);
        jdbcTemplate.update("""
                INSERT INTO attractions (content_id, title, content_type_id, sido_code, gugun_code, interest_tags, tag_source)
                VALUES (?, '자동 장소', ?, ?, ?, 'NATURE', 'AUTO')""", CONTENT_AUTO, TYPE, SIDO, GUGUN);
    }

    private static Attraction fromApi(int contentId, Integer gugun, String tags) {
        Attraction attraction = new Attraction();
        attraction.setContentId(contentId);
        attraction.setTitle("바뀐 이름");
        attraction.setContentTypeId(TYPE);
        if (gugun != null) {
            attraction.setSidoCode(SIDO);
            attraction.setGugunCode(gugun);
        }
        attraction.setAddress("바뀐 주소");
        attraction.setLatitude(new BigDecimal("33.5"));
        attraction.setLongitude(new BigDecimal("126.5"));
        attraction.setLclsSystm1("NA");
        attraction.setInterestTags(tags);
        attraction.setSyncedAt(LocalDateTime.of(2026, 12, 17, 4, 0));
        return attraction;
    }

    @Test
    void updateFromApi_manualRowKeepsTags_andPilotValues() {
        attractionDao.updateFromApi(fromApi(CONTENT_MANUAL, GUGUN_OTHER, "SEA"));

        Attraction row = attractionDao.findByContentId(CONTENT_MANUAL);
        assertThat(row.getTitle()).isEqualTo("바뀐 이름");
        assertThat(row.getGugunCode()).isEqualTo(GUGUN_OTHER);
        assertThat(row.getInterestTags()).isEqualTo("NATURE");
        assertThat(row.getTagSource()).isEqualTo("MANUAL");
        assertThat(row.getOverview()).isEqualTo("소개");
        assertThat(row.getDefaultStayMinutes()).isEqualTo(90);
        assertThat(row.getSyncedAt()).isEqualTo(LocalDateTime.of(2026, 12, 17, 4, 0));
    }

    @Test
    void updateFromApi_autoRowRetagged_andRegionKeptWhenNull() {
        attractionDao.updateFromApi(fromApi(CONTENT_AUTO, null, null));

        Attraction row = attractionDao.findByContentId(CONTENT_AUTO);
        assertThat(row.getGugunCode()).isEqualTo(GUGUN);
        assertThat(row.getInterestTags()).isNull();
        assertThat(row.getTagSource()).isEqualTo("AUTO");
    }

    @Test
    void insertFromApi_setsNoAndAuto() {
        int contentId = 900_000_003;
        jdbcTemplate.update("DELETE FROM attractions WHERE content_id = ?", contentId);
        Attraction attraction = fromApi(contentId, GUGUN, "SEA");

        attractionDao.insertFromApi(attraction);

        assertThat(attraction.getAttractionNo()).isNotNull();
        Attraction row = attractionDao.findByContentId(contentId);
        assertThat(row.getTagSource()).isEqualTo("AUTO");
        assertThat(row.getInterestTags()).isEqualTo("SEA");
        assertThat(row.getDefaultStayMinutes()).isNull();
    }

    @Test
    void syncLog_insertFinishAndQueries() {
        jdbcTemplate.update("DELETE FROM attraction_sync_logs WHERE sido_code = ?", SIDO);
        AttractionSyncLog log = new AttractionSyncLog();
        log.setSidoCode(SIDO);
        log.setStatus(SyncStatus.RUNNING);
        log.setStartedAt(LocalDateTime.now().withNano(0));
        syncLogDao.insert(log);

        assertThat(log.getSyncId()).isNotNull();
        assertThat(syncLogDao.existsRunning(SIDO, 30)).isTrue();
        assertThat(syncLogDao.findLastSuccessAt(SIDO)).isNull();

        log.setStatus(SyncStatus.SUCCESS);
        log.setFinishedAt(LocalDateTime.now().withNano(0));
        log.setFetchedCount(3);
        log.setInsertedCount(1);
        log.setUpdatedCount(1);
        log.setSkippedCount(1);
        syncLogDao.finish(log);

        assertThat(syncLogDao.existsRunning(SIDO, 30)).isFalse();
        assertThat(syncLogDao.findLastSuccessAt(SIDO)).isEqualTo(log.getStartedAt());
        List<AttractionSyncLog> recent = syncLogDao.findRecent(1);
        assertThat(recent).hasSize(1);
        assertThat(recent.getFirst().getStatus()).isEqualTo(SyncStatus.SUCCESS);
        assertThat(recent.getFirst().getRequestedBy()).isNull();
        assertThat(recent.getFirst().getSkippedCount()).isEqualTo(1);
    }

    @Test
    void staleRunning_isNotRunning_andFailStaleMarksFailed() {
        jdbcTemplate.update("DELETE FROM attraction_sync_logs WHERE sido_code = ?", SIDO);
        jdbcTemplate.update("INSERT INTO attraction_sync_logs (sido_code, status, started_at) VALUES (?, 'RUNNING', NOW() - INTERVAL 31 MINUTE)", SIDO);

        assertThat(syncLogDao.existsRunning(SIDO, 30)).isFalse();
        assertThat(syncLogDao.failStale(30, "멈춤")).isGreaterThanOrEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT status FROM attraction_sync_logs WHERE sido_code = ? ORDER BY sync_id DESC LIMIT 1",
                String.class, SIDO)).isEqualTo("FAILED");
    }

    @Test
    void interestTagMappings_readAll() {
        jdbcTemplate.update("REPLACE INTO interest_tag_mappings (lcls_code, interest_tag) VALUES ('ZZTEST', 'SEA')");

        assertThat(interestTagMappingDao.findAll())
                .anySatisfy(mapping -> {
                    assertThat(mapping.getLclsCode()).isEqualTo("ZZTEST");
                    assertThat(mapping.getInterestTag()).isEqualTo("SEA");
                });
    }
}
