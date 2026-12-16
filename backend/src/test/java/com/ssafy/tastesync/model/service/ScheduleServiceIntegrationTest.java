package com.ssafy.tastesync.model.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.tastesync.model.dto.enums.RuleCode;
import com.ssafy.tastesync.model.dto.enums.ValidationStatus;
import com.ssafy.tastesync.model.dto.response.ValidationIssue;
import com.ssafy.tastesync.model.dao.MemberDao;
import com.ssafy.tastesync.model.dao.TripDao;
import com.ssafy.tastesync.model.dao.TripDayDao;
import com.ssafy.tastesync.model.dao.TripItemDao;
import com.ssafy.tastesync.model.dao.TripMemberDao;
import com.ssafy.tastesync.model.dto.Member;
import com.ssafy.tastesync.model.dto.Trip;
import com.ssafy.tastesync.model.dto.TripDay;
import com.ssafy.tastesync.model.dto.TripItem;
import com.ssafy.tastesync.model.dto.TripMember;
import com.ssafy.tastesync.model.dto.enums.TripRole;
import com.ssafy.tastesync.model.dto.request.ItemCreateRequest;
import com.ssafy.tastesync.model.dto.request.ItemOrderRequest;
import com.ssafy.tastesync.model.dto.request.ItemUpdateRequest;
import com.ssafy.tastesync.model.dto.response.DayResponse;
import com.ssafy.tastesync.model.dto.response.ItemResponse;
import com.ssafy.tastesync.model.dto.response.ScheduleChangeResponse;
import com.ssafy.tastesync.model.dto.response.ScheduleItem;

/**
 * 로컬 MySQL tastesync_test DB 에서 일정 편집을 Mapper XML 까지 실제로 실행한다. 각 테스트는 롤백된다.
 * 순서 다시 매기기, 일차 이동, 일차 교체(replaceDay)처럼 여러 쿼리가 맞물리는 동작을 여기서 확인한다.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ScheduleServiceIntegrationTest {

    private static final int SIDO_CODE = 39;
    private static final LocalDate START = LocalDate.of(2026, 12, 24);

    @Autowired
    private ScheduleService scheduleService;
    @Autowired
    private TripDao tripDao;
    @Autowired
    private TripDayDao tripDayDao;
    @Autowired
    private TripItemDao tripItemDao;
    @Autowired
    private TripMemberDao tripMemberDao;
    @Autowired
    private MemberDao memberDao;
    @Autowired
    private TripVersionService tripVersionService;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Member owner;
    private Trip trip;
    private TripDay day1;
    private TripDay day2;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("INSERT IGNORE INTO sidos (sido_code, sido_name) VALUES (?, ?)", SIDO_CODE, "제주도");
        owner = Member.newUser("schedule-owner@example.com",
                "$2a$10$dummyhashdummyhashdummyhashdummyhashdummyhashdummyha", "방장");
        memberDao.insert(owner);
        trip = Trip.newTrip(owner.getMno(), "제주 여행", START, START.plusDays(1), SIDO_CODE, null);
        tripDao.insert(trip);
        tripDayDao.insertAll(List.of(TripDay.of(trip.getTripId(), 1, START),
                TripDay.of(trip.getTripId(), 2, START.plusDays(1))));
        tripMemberDao.insert(TripMember.of(trip.getTripId(), owner.getMno(), TripRole.OWNER));
        List<TripDay> days = tripDayDao.findByTripId(trip.getTripId());
        day1 = days.get(0);
        day2 = days.get(1);
    }

    @Test
    void create_threeItems_appendInOrderAndReturnDay() {
        add(day1, "A", 0L);
        add(day1, "B", 1L);
        ScheduleChangeResponse response = add(day1, "C", 2L);

        assertThat(response.version()).isEqualTo(3L);
        DayResponse day = response.days().get(0);
        assertThat(day.items()).extracting(ItemResponse::placeName).containsExactly("A", "B", "C");
        assertThat(day.items()).extracting(ItemResponse::sortOrder).containsExactly(1, 2, 3);
        assertThat(day.totalCost()).isEqualTo(15000);
        assertThat(day.items().get(0).visitTime()).isEqualTo(LocalTime.of(9, 30));
        assertThat(tripDao.findById(trip.getTripId()).getVersion()).isEqualTo(3L);
    }

    @Test
    void create_sameVisitTime_responseCarriesOverlapValidation() {
        add(day1, "A", 0L);
        ScheduleChangeResponse response = add(day1, "B", 1L);

        DayResponse day = response.days().get(0);
        assertThat(day.validation().status()).isEqualTo(ValidationStatus.HAS_ERRORS);
        assertThat(day.validation().issues()).extracting(ValidationIssue::ruleCode, ValidationIssue::itemOrder)
                .containsExactly(tuple(RuleCode.TIME_OVERLAP, 2));
    }

    @Test
    void update_sameDay_changesFieldsAndClearsBlankMemo() {
        Long itemId = itemIds(add(day1, "A", 0L)).get(0);

        ScheduleChangeResponse response = scheduleService.update(owner.getMno(), trip.getTripId(), itemId,
                new ItemUpdateRequest(1L, null, null, null, "  새 장소 ", "주소", null, null,
                        LocalTime.of(14, 0), 60, null, "   "));

        assertThat(response.days()).hasSize(1);
        TripItem saved = tripItemDao.findByIdAndTripId(itemId, trip.getTripId());
        assertThat(saved.getPlaceName()).isEqualTo("새 장소");
        assertThat(saved.getLatitude()).isNull();
        assertThat(saved.getCost()).isNull();
        assertThat(saved.getMemo()).isNull();
        assertThat(response.days().get(0).hasUnknownCost()).isTrue();
    }

    @Test
    void update_moveToOtherDay_appendsThereAndRenumbersSource() {
        add(day1, "A", 0L);
        add(day1, "B", 1L);
        add(day1, "C", 2L);
        add(day2, "D", 3L);
        Long itemA = tripItemDao.findByDayId(day1.getDayId()).get(0).getItemId();

        ScheduleChangeResponse response = scheduleService.update(owner.getMno(), trip.getTripId(), itemA,
                new ItemUpdateRequest(4L, day2.getDayId(), null, null, "A", null, null, null, null, null, null, null));

        assertThat(response.days()).extracting(DayResponse::dayNo).containsExactly(1, 2);
        assertThat(response.days().get(0).items()).extracting(ItemResponse::placeName).containsExactly("B", "C");
        assertThat(response.days().get(0).items()).extracting(ItemResponse::sortOrder).containsExactly(1, 2);
        assertThat(response.days().get(1).items()).extracting(ItemResponse::placeName).containsExactly("D", "A");
        assertThat(response.days().get(1).items()).extracting(ItemResponse::sortOrder).containsExactly(1, 2);
    }

    @Test
    void deleteItem_middle_renumbersRest() {
        add(day1, "A", 0L);
        add(day1, "B", 1L);
        add(day1, "C", 2L);
        Long itemB = tripItemDao.findByDayId(day1.getDayId()).get(1).getItemId();

        ScheduleChangeResponse response = scheduleService.deleteItem(owner.getMno(), trip.getTripId(), itemB, 3L);

        assertThat(response.version()).isEqualTo(4L);
        assertThat(response.days().get(0).items()).extracting(ItemResponse::placeName).containsExactly("A", "C");
        assertThat(response.days().get(0).items()).extracting(ItemResponse::sortOrder).containsExactly(1, 2);
    }

    @Test
    void changeOrder_reverse_savesNewOrder() {
        add(day1, "A", 0L);
        add(day1, "B", 1L);
        List<Long> ids = itemIds(add(day1, "C", 2L));

        scheduleService.changeOrder(owner.getMno(), trip.getTripId(), day1.getDayId(),
                new ItemOrderRequest(3L, ids.reversed()));

        assertThat(tripItemDao.findByDayId(day1.getDayId())).extracting(TripItem::getPlaceName)
                .containsExactly("C", "B", "A");
    }

    @Test
    void findByIdAndTripId_otherTrip_returnsNull() {
        Long itemId = itemIds(add(day1, "A", 0L)).get(0);

        assertThat(tripItemDao.findByIdAndTripId(itemId, -1L)).isNull();
    }

    @Test
    void replaceDay_replacesAllItemsInGivenOrder() {
        add(day1, "기존1", 0L);
        add(day1, "기존2", 1L);
        add(day2, "다른 일차", 2L);
        List<ScheduleItem> items = List.of(
                new ScheduleItem(null, 9, null, "새1", "주소1", null, null, LocalTime.of(10, 0), 60, 1000),
                new ScheduleItem(null, 9, null, "새2", null, null, null, null, null, null));

        tripVersionService.advance(trip.getTripId(), 3L);
        DayResponse day = scheduleService.replaceDay(trip.getTripId(), day1.getDayId(), items);

        assertThat(day.items()).extracting(ItemResponse::placeName).containsExactly("새1", "새2");
        assertThat(day.items()).extracting(ItemResponse::sortOrder).containsExactly(1, 2);
        assertThat(day.hasUnknownCost()).isTrue();
        assertThat(tripItemDao.findByDayId(day2.getDayId())).extracting(TripItem::getPlaceName)
                .containsExactly("다른 일차");
    }

    @Test
    void create_attraction_savesReferenceValuesWithDefaults() {
        jdbcTemplate.update("INSERT IGNORE INTO guguns (sido_code, gugun_code, gugun_name) VALUES (?, ?, ?)", SIDO_CODE, 4, "서귀포시");
        jdbcTemplate.update("INSERT IGNORE INTO content_types (content_type_id, content_type_name) VALUES (?, ?)", 12, "관광지");
        jdbcTemplate.update("""
                INSERT INTO attractions (title, content_type_id, sido_code, gugun_code, address, latitude, longitude,
                                         default_stay_minutes, estimated_cost)
                VALUES ('성산일출봉', 12, ?, 4, '제주특별자치도 서귀포시 성산읍', 33.45806, 126.94250, 90, 5000)
                """, SIDO_CODE);
        Long attractionNo = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);

        scheduleService.create(owner.getMno(), trip.getTripId(), day1.getDayId(),
                new ItemCreateRequest(0L, attractionNo, null, "화면이 보낸 이름", null,
                        null, null, LocalTime.of(7, 0), null, null, null));

        TripItem saved = tripItemDao.findByDayId(day1.getDayId()).get(0);
        assertThat(saved.getAttractionNo()).isEqualTo(attractionNo);
        assertThat(saved.getPlaceName()).isEqualTo("성산일출봉");
        assertThat(saved.getAddress()).isEqualTo("제주특별자치도 서귀포시 성산읍");
        assertThat(saved.getLatitude()).isEqualByComparingTo("33.45806");
        assertThat(saved.getStayMinutes()).isEqualTo(90);
        assertThat(saved.getCost()).isEqualTo(5000);
    }

    private ScheduleChangeResponse add(TripDay day, String placeName, long expectedVersion) {
        return scheduleService.create(owner.getMno(), trip.getTripId(), day.getDayId(),
                new ItemCreateRequest(expectedVersion, null, null, placeName, null,
                        new BigDecimal("33.45806"), new BigDecimal("126.94250"), LocalTime.of(9, 30), 90, 5000, null));
    }

    private static List<Long> itemIds(ScheduleChangeResponse response) {
        return response.days().get(0).items().stream().map(ItemResponse::itemId).toList();
    }
}
