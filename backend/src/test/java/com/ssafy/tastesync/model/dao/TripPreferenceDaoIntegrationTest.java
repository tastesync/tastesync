package com.ssafy.tastesync.model.dao;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.tastesync.model.dto.Member;
import com.ssafy.tastesync.model.dto.MemberPreferenceRow;
import com.ssafy.tastesync.model.dto.Trip;
import com.ssafy.tastesync.model.dto.TripDay;
import com.ssafy.tastesync.model.dto.TripMember;
import com.ssafy.tastesync.model.dto.TripPreference;
import com.ssafy.tastesync.model.dto.enums.TripRole;

/**
 * 로컬 MySQL tastesync_test DB 에서 동행자 선호 Mapper XML 을 확인한다. 각 테스트는 롤백된다.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class TripPreferenceDaoIntegrationTest {

    private static final int SIDO_CODE = 39;
    private static final LocalDate START = LocalDate.of(2026, 12, 24);

    @Autowired
    private TripPreferenceDao tripPreferenceDao;
    @Autowired
    private TripDao tripDao;
    @Autowired
    private TripDayDao tripDayDao;
    @Autowired
    private TripMemberDao tripMemberDao;
    @Autowired
    private MemberDao memberDao;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Member owner;
    private Member joiner;
    private Member outsider;
    private Trip trip;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("INSERT IGNORE INTO sidos (sido_code, sido_name) VALUES (?, ?)", SIDO_CODE, "제주도");
        owner = insertMember("pref-owner@example.com", "방장");
        joiner = insertMember("pref-joiner@example.com", "참여자");
        outsider = insertMember("pref-outsider@example.com", "외부인");

        trip = Trip.newTrip(owner.getMno(), "선호 테스트 여행", START, START, SIDO_CODE, 300000);
        tripDao.insert(trip);
        tripDayDao.insertAll(List.of(TripDay.of(trip.getTripId(), 1, START)));
        tripMemberDao.insert(TripMember.of(trip.getTripId(), owner.getMno(), TripRole.OWNER));
        tripMemberDao.insert(TripMember.of(trip.getTripId(), joiner.getMno(), TripRole.MEMBER));
    }

    @Test
    void upsert_twice_keepsOneRowWithLatestTags() {
        assertThat(tripPreferenceDao.upsert(TripPreference.of(trip.getTripId(), joiner.getMno(), "NATURE,SEA"))).isEqualTo(1);
        tripPreferenceDao.upsert(TripPreference.of(trip.getTripId(), joiner.getMno(), "RESTAURANT"));

        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM trip_preferences WHERE trip_id = ? AND mno = ?",
                Integer.class, trip.getTripId(), joiner.getMno());
        assertThat(rows).isEqualTo(1);

        MemberPreferenceRow mine = tripPreferenceDao.findByMembers(trip.getTripId()).get(1);
        assertThat(mine.getMno()).isEqualTo(joiner.getMno());
        assertThat(mine.getName()).isEqualTo("참여자");
        assertThat(mine.getInterestTags()).isEqualTo("RESTAURANT");
    }

    @Test
    void findByMembers_includesNotSubmitted_joinedOrder() {
        tripPreferenceDao.upsert(TripPreference.of(trip.getTripId(), joiner.getMno(), "CAFE"));

        List<MemberPreferenceRow> rows = tripPreferenceDao.findByMembers(trip.getTripId());

        assertThat(rows).extracting(MemberPreferenceRow::getMno).containsExactly(owner.getMno(), joiner.getMno());
        assertThat(rows.get(0).getInterestTags()).isNull();
        assertThat(rows.get(1).getInterestTags()).isEqualTo("CAFE");
    }

    @Test
    void findByMembers_onlyTripMembers_outsiderExcluded() {
        assertThat(tripPreferenceDao.findByMembers(trip.getTripId()))
                .extracting(MemberPreferenceRow::getMno).doesNotContain(outsider.getMno());
        assertThat(tripPreferenceDao.findByMembers(-1L)).isEmpty();
    }

    @Test
    void leavingTrip_deletesPreferenceByCascade() {
        tripPreferenceDao.upsert(TripPreference.of(trip.getTripId(), joiner.getMno(), "NIGHT_VIEW"));

        jdbcTemplate.update("DELETE FROM trip_members WHERE trip_id = ? AND mno = ?", trip.getTripId(), joiner.getMno());

        assertThat(tripPreferenceDao.findByMembers(trip.getTripId()))
                .extracting(MemberPreferenceRow::getMno).containsExactly(owner.getMno());
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM trip_preferences WHERE trip_id = ?", Integer.class, trip.getTripId());
        assertThat(rows).isZero();
    }

    private Member insertMember(String email, String name) {
        Member member = Member.newUser(email, "$2a$10$dummyhashdummyhashdummyhashdummyhashdummyhashdummyha", name);
        memberDao.insert(member);
        return member;
    }
}
