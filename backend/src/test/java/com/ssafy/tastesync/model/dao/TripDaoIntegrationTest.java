package com.ssafy.tastesync.model.dao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.model.dto.Member;
import com.ssafy.tastesync.model.dto.Trip;
import com.ssafy.tastesync.model.dto.TripDay;
import com.ssafy.tastesync.model.dto.TripMember;
import com.ssafy.tastesync.model.dto.TripMemberRow;
import com.ssafy.tastesync.model.dto.TripSummaryRow;
import com.ssafy.tastesync.model.dto.enums.TripRole;
import com.ssafy.tastesync.model.service.TripVersionService;

/**
 * 로컬 MySQL tastesync_test DB 에서 여행 Mapper XML 과 version 갱신을 확인한다. 각 테스트는 롤백된다.
 * 시도 기준 데이터가 아직 없을 수 있어서 테스트 안에서 넣는다(INSERT IGNORE, 롤백됨).
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class TripDaoIntegrationTest {

    private static final int SIDO_CODE = 39;
    private static final LocalDate START = LocalDate.of(2026, 12, 24);

    @Autowired
    private TripDao tripDao;
    @Autowired
    private TripDayDao tripDayDao;
    @Autowired
    private TripMemberDao tripMemberDao;
    @Autowired
    private MemberDao memberDao;
    @Autowired
    private TripVersionService tripVersionService;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Member owner;
    private Member joiner;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("INSERT IGNORE INTO sidos (sido_code, sido_name) VALUES (?, ?)", SIDO_CODE, "제주도");
        owner = insertMember("trip-owner@example.com", "방장");
        joiner = insertMember("trip-joiner@example.com", "참여자");
    }

    @Test
    void insertTripDaysAndOwner_thenFind_mapsAllColumns() {
        Trip trip = insertTrip(owner, "제주 여행", 3);

        Trip found = tripDao.findById(trip.getTripId());
        assertThat(found.getTitle()).isEqualTo("제주 여행");
        assertThat(found.getVersion()).isZero();
        assertThat(found.getStartDate()).isEqualTo(START);
        assertThat(found.getCreatedAt()).isNotNull();
        assertThat(tripDao.findDetailById(trip.getTripId()).getSidoName()).isNotBlank();
        assertThat(tripDao.existsById(trip.getTripId())).isTrue();
        assertThat(tripDao.existsById(-1L)).isFalse();

        List<TripDay> days = tripDayDao.findByTripId(trip.getTripId());
        assertThat(days).extracting(TripDay::getDayNo).containsExactly(1, 2, 3);
        assertThat(tripDayDao.findById(days.get(2).getDayId()).getDate()).isEqualTo(START.plusDays(2));

        TripMember member = tripMemberDao.findByTripIdAndMno(trip.getTripId(), owner.getMno());
        assertThat(member.getRole()).isEqualTo(TripRole.OWNER);
        assertThat(member.getJoinedAt()).isNotNull();
        assertThat(tripMemberDao.findByTripIdAndMno(trip.getTripId(), joiner.getMno())).isNull();
    }

    @Test
    void findByMno_returnsOnlyMyTripsWithRoleAndCount() {
        Trip mine = insertTrip(owner, "내 여행", 1);
        Trip joined = insertTrip(joiner, "참여한 여행", 1);
        tripMemberDao.insert(TripMember.of(joined.getTripId(), owner.getMno(), TripRole.MEMBER));
        insertTrip(joiner, "남의 여행", 1);

        List<TripSummaryRow> rows = tripDao.findByMno(owner.getMno());

        assertThat(rows).extracting(TripSummaryRow::getTripId)
                .containsExactlyInAnyOrder(mine.getTripId(), joined.getTripId());
        TripSummaryRow joinedRow = rows.stream()
                .filter(row -> row.getTripId().equals(joined.getTripId())).findFirst().orElseThrow();
        assertThat(joinedRow.getMyRole()).isEqualTo(TripRole.MEMBER);
        assertThat(joinedRow.getMemberCount()).isEqualTo(2);
        assertThat(joinedRow.getSidoName()).isNotBlank();
    }

    @Test
    void findByMno_seaOrNaturePlace_becomesCover() {
        Trip trip = insertTrip(owner, "제주 여행", 2);
        List<TripDay> days = tripDayDao.findByTripId(trip.getTripId());
        insertItem(days.get(0), 1, insertAttraction("카페", "CAFE", "cafe.jpg"));
        insertItem(days.get(0), 2, insertAttraction("사진 없는 해변", "SEA", ""));
        insertItem(days.get(1), 1, insertAttraction("해변", "LEPORTS,SEA", "sea.jpg"));
        insertItem(days.get(1), 2, insertAttraction("오름", "NATURE", "nature.jpg"));

        assertThat(findCover(trip)).isEqualTo("sea.jpg");
    }

    @Test
    void findByMno_noSeaOrNaturePlace_firstPhotoBecomesCover() {
        Trip trip = insertTrip(owner, "제주 여행", 1);
        TripDay day = tripDayDao.findByTripId(trip.getTripId()).get(0);
        insertItem(day, 1, null);
        insertItem(day, 2, insertAttraction("태그 없는 곳", null, "first.jpg"));
        insertItem(day, 3, insertAttraction("카페", "CAFE", "cafe.jpg"));

        assertThat(findCover(trip)).isEqualTo("first.jpg");
    }

    @Test
    void findByMno_noPhoto_coverIsNull() {
        Trip trip = insertTrip(owner, "제주 여행", 1);
        assertThat(findCover(trip)).isNull();

        insertItem(tripDayDao.findByTripId(trip.getTripId()).get(0), 1, insertAttraction("해변", "SEA", null));
        assertThat(findCover(trip)).isNull();
    }

    @Test
    void findMembersByTripId_ownerFirstWithName() {
        Trip trip = insertTrip(owner, "제주 여행", 1);
        tripMemberDao.insert(TripMember.of(trip.getTripId(), joiner.getMno(), TripRole.MEMBER));

        List<TripMemberRow> members = tripMemberDao.findByTripId(trip.getTripId());

        assertThat(members).extracting(TripMemberRow::getName).containsExactly("방장", "참여자");
        assertThat(members.get(0).getRole()).isEqualTo(TripRole.OWNER);
    }

    @Test
    void update_changesTitleAndBudgetOnly() {
        Trip trip = insertTrip(owner, "제주 여행", 2);

        assertThat(tripDao.update(trip.getTripId(), "새 제목", null)).isEqualTo(1);

        Trip found = tripDao.findById(trip.getTripId());
        assertThat(found.getTitle()).isEqualTo("새 제목");
        assertThat(found.getBudget()).isNull();
        assertThat(found.getEndDate()).isEqualTo(START.plusDays(1));
        assertThat(found.getVersion()).isZero();
    }

    @Test
    void advance_sameVersion_increasesAndOldVersionConflicts() {
        Trip trip = insertTrip(owner, "제주 여행", 1);

        assertThat(tripVersionService.advance(trip.getTripId(), 0L)).isEqualTo(1L);
        assertThat(tripDao.findById(trip.getTripId()).getVersion()).isEqualTo(1L);

        assertThatThrownBy(() -> tripVersionService.advance(trip.getTripId(), 0L))
                .isInstanceOf(BusinessException.class)
                .extracting("resCode").isEqualTo(ResCode.T007);
        assertThat(tripDao.findById(trip.getTripId()).getVersion()).isEqualTo(1L);
    }

    @Test
    void delete_removesDaysAndMembersByCascade() {
        Trip trip = insertTrip(owner, "제주 여행", 2);
        tripMemberDao.insert(TripMember.of(trip.getTripId(), joiner.getMno(), TripRole.MEMBER));

        assertThat(tripDao.delete(trip.getTripId())).isEqualTo(1);

        assertThat(tripDao.findById(trip.getTripId())).isNull();
        assertThat(tripDayDao.findByTripId(trip.getTripId())).isEmpty();
        assertThat(tripMemberDao.findByTripId(trip.getTripId())).isEmpty();
    }

    private String findCover(Trip trip) {
        return tripDao.findByMno(owner.getMno()).stream()
                .filter(row -> row.getTripId().equals(trip.getTripId())).findFirst().orElseThrow().getCoverImage();
    }

    private Long insertAttraction(String title, String tags, String image) {
        jdbcTemplate.update("INSERT IGNORE INTO guguns (sido_code, gugun_code, gugun_name) VALUES (?, 4, '서귀포시')", SIDO_CODE);
        jdbcTemplate.update("INSERT IGNORE INTO content_types (content_type_id, content_type_name) VALUES (12, '관광지')");
        jdbcTemplate.update("""
                INSERT INTO attractions (title, content_type_id, sido_code, gugun_code, first_image1, interest_tags)
                VALUES (?, 12, ?, 4, ?, ?)
                """, title, SIDO_CODE, image, tags);
        return jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
    }

    private void insertItem(TripDay day, int sortOrder, Long attractionNo) {
        jdbcTemplate.update("INSERT INTO trip_items (day_id, attraction_no, place_name, sort_order) VALUES (?, ?, '장소', ?)",
                day.getDayId(), attractionNo, sortOrder);
    }

    private Member insertMember(String email, String name) {
        Member member = Member.newUser(email, "$2a$10$dummyhashdummyhashdummyhashdummyhashdummyhashdummyha", name);
        memberDao.insert(member);
        return member;
    }

    private Trip insertTrip(Member creator, String title, int dayCount) {
        Trip trip = Trip.newTrip(creator.getMno(), title, START, START.plusDays(dayCount - 1), SIDO_CODE, 500000);
        assertThat(tripDao.insert(trip)).isEqualTo(1);
        List<TripDay> days = new java.util.ArrayList<>();
        for (int dayNo = 1; dayNo <= dayCount; dayNo++) {
            days.add(TripDay.of(trip.getTripId(), dayNo, START.plusDays(dayNo - 1)));
        }
        assertThat(tripDayDao.insertAll(days)).isEqualTo(dayCount);
        tripMemberDao.insert(TripMember.of(trip.getTripId(), creator.getMno(), TripRole.OWNER));
        return trip;
    }
}
