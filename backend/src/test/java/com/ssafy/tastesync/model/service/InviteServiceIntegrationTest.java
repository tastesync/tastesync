package com.ssafy.tastesync.model.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.model.dao.MemberDao;
import com.ssafy.tastesync.model.dao.TripDao;
import com.ssafy.tastesync.model.dao.TripMemberDao;
import com.ssafy.tastesync.model.dto.Member;
import com.ssafy.tastesync.model.dto.Trip;
import com.ssafy.tastesync.model.dto.TripMember;
import com.ssafy.tastesync.model.dto.enums.TripRole;
import com.ssafy.tastesync.model.dto.response.InviteResponse;
import com.ssafy.tastesync.model.dto.response.TripDetailResponse;
import com.ssafy.tastesync.model.dto.response.TripJoinResponse;

/**
 * 로컬 MySQL tastesync_test DB 에서 초대·참여를 Mapper XML 까지 실제로 실행한다. 각 테스트는 롤백된다.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class InviteServiceIntegrationTest {

    private static final int SIDO_CODE = 39;
    private static final LocalDate START = LocalDate.of(2026, 12, 24);
    private static final String HASH = "$2a$10$dummyhashdummyhashdummyhashdummyhashdummyhashdummyha";

    @Autowired
    private InviteService inviteService;
    @Autowired
    private TripService tripService;
    @Autowired
    private TripDao tripDao;
    @Autowired
    private TripMemberDao tripMemberDao;
    @Autowired
    private MemberDao memberDao;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Member owner;
    private Trip trip;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("INSERT IGNORE INTO sidos (sido_code, sido_name) VALUES (?, ?)", SIDO_CODE, "제주도");
        owner = member("invite-owner");
        trip = Trip.newTrip(owner.getMno(), "제주 여행", START, START, SIDO_CODE, null);
        tripDao.insert(trip);
        tripMemberDao.insert(TripMember.of(trip.getTripId(), owner.getMno(), TripRole.OWNER));
    }

    @Test
    void issueTwice_oldCodeStopsWorkingAndDetailShowsNewCode() {
        InviteResponse first = inviteService.issue(owner.getMno(), trip.getTripId());
        InviteResponse second = inviteService.issue(owner.getMno(), trip.getTripId());

        assertThat(second.code()).hasSize(8).matches("[A-Z0-9]{8}").isNotEqualTo(first.code());
        Member guest = member("invite-guest");
        assertCode(() -> inviteService.join(guest.getMno(), first.code()), ResCode.T006);

        TripDetailResponse detail = tripService.getDetail(owner.getMno(), trip.getTripId());
        assertThat(detail.invite().code()).isEqualTo(second.code());
        assertThat(detail.invite().expired()).isFalse();
        assertThat(detail.version()).isZero();
    }

    @Test
    void join_newThenAgain_addsOnceAndKeepsVersion() {
        String code = inviteService.issue(owner.getMno(), trip.getTripId()).code();
        Member guest = member("invite-guest");

        TripJoinResponse joined = inviteService.join(guest.getMno(), code.toLowerCase());
        TripJoinResponse again = inviteService.join(guest.getMno(), code);

        assertThat(joined.alreadyJoined()).isFalse();
        assertThat(joined.role()).isEqualTo(TripRole.MEMBER);
        assertThat(joined.joinedAt()).isNotNull();
        assertThat(again.alreadyJoined()).isTrue();
        assertThat(tripMemberDao.countByTripId(trip.getTripId())).isEqualTo(2);
        assertThat(tripDao.findById(trip.getTripId()).getVersion()).isZero();
    }

    @Test
    void join_sixMembersAlready_throwsT008() {
        String code = inviteService.issue(owner.getMno(), trip.getTripId()).code();
        for (int i = 1; i <= 5; i++) {
            inviteService.join(member("invite-guest" + i).getMno(), code);
        }
        Member seventh = member("invite-seventh");

        assertCode(() -> inviteService.join(seventh.getMno(), code), ResCode.T008);
        assertThat(tripMemberDao.countByTripId(trip.getTripId())).isEqualTo(6);
    }

    @Test
    void issue_byMember_throwsA004() {
        String code = inviteService.issue(owner.getMno(), trip.getTripId()).code();
        Member guest = member("invite-guest");
        inviteService.join(guest.getMno(), code);

        assertCode(() -> inviteService.issue(guest.getMno(), trip.getTripId()), ResCode.A004);
    }

    private Member member(String name) {
        Member member = Member.newUser(name + "@example.com", HASH, name.substring(0, Math.min(name.length(), 20)));
        memberDao.insert(member);
        return member;
    }

    private void assertCode(Runnable call, ResCode code) {
        assertThatThrownBy(call::run).isInstanceOf(BusinessException.class)
                .extracting("resCode").isEqualTo(code);
    }
}
