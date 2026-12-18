package com.ssafy.tastesync.model.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.model.dao.MemberDao;
import com.ssafy.tastesync.model.dao.TripDao;
import com.ssafy.tastesync.model.dao.TripMemberDao;
import com.ssafy.tastesync.model.dto.Member;
import com.ssafy.tastesync.model.dto.Trip;
import com.ssafy.tastesync.model.dto.TripMember;
import com.ssafy.tastesync.model.dto.enums.TripRole;

/**
 * 두 요청이 동시에 참여할 때 정원과 중복 참여를 지키는지 실제 MySQL 로 확인한다.
 * 서로 다른 트랜잭션이 상대의 저장을 봐야 하므로 롤백하지 않고, 만든 행은 끝나고 직접 지운다.
 * join 은 코드를 읽은 뒤, 여행을 잠그기 전에 시각을 읽는다. 그 순간 두 요청을 만나게 해서 늘 같은 순서로 겹치게 한다.
 */
@SpringBootTest
@ActiveProfiles("test")
class InviteServiceConcurrencyTest {

    private static final int SIDO_CODE = 39;
    private static final LocalDate START = LocalDate.of(2026, 12, 24);
    private static final String HASH = "$2a$10$dummyhashdummyhashdummyhashdummyhashdummyhashdummyha";
    private static final int TIMEOUT_SECONDS = 20;

    @TestConfiguration
    static class MeetingClockConfig {
        @Bean
        @Primary
        MeetingClock meetingClock() {
            return new MeetingClock(Clock.system(ZoneId.of("Asia/Seoul")));
        }
    }

    @Autowired
    private InviteService inviteService;
    @Autowired
    private TripDao tripDao;
    @Autowired
    private TripMemberDao tripMemberDao;
    @Autowired
    private MemberDao memberDao;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private MeetingClock clock;

    private final List<Long> memberNos = new ArrayList<>();
    private boolean sidoInserted;
    private Long tripId;
    private Long ownerNo;

    @BeforeEach
    void setUp() {
        sidoInserted = jdbcTemplate.update(
                "INSERT IGNORE INTO sidos (sido_code, sido_name) VALUES (?, ?)", SIDO_CODE, "제주도") > 0;
        ownerNo = member();
        Trip trip = Trip.newTrip(ownerNo, "제주 여행", START, START, SIDO_CODE, null);
        tripDao.insert(trip);
        tripId = trip.getTripId();
        tripMemberDao.insert(TripMember.of(tripId, ownerNo, TripRole.OWNER));
    }

    @AfterEach
    void cleanUp() {
        clock.barrier = null;
        if (tripId != null) {
            jdbcTemplate.update("DELETE FROM trips WHERE trip_id = ?", tripId);
        }
        memberNos.forEach(mno -> jdbcTemplate.update("DELETE FROM members WHERE mno = ?", mno));
        if (sidoInserted) {
            jdbcTemplate.update("DELETE FROM sidos WHERE sido_code = ?", SIDO_CODE);
        }
    }

    @Test
    void join_twoMembersForLastSeat_onlyOneJoins() throws Exception {
        for (int i = 0; i < 4; i++) {
            tripMemberDao.insert(TripMember.of(tripId, member(), TripRole.MEMBER));
        }
        String code = inviteService.issue(ownerNo, tripId).code();

        List<String> results = joinTogether(code, member(), member());

        assertThat(results).containsExactlyInAnyOrder("JOINED", "T008");
        assertThat(tripMemberDao.countByTripId(tripId)).isEqualTo(6);
    }

    @Test
    void join_sameMemberTwice_secondIsAlreadyJoined() throws Exception {
        String code = inviteService.issue(ownerNo, tripId).code();
        Long guestNo = member();

        List<String> results = joinTogether(code, guestNo, guestNo);

        assertThat(results).containsExactlyInAnyOrder("JOINED", "ALREADY_JOINED");
        assertThat(tripMemberDao.countByTripId(tripId)).isEqualTo(2);
    }

    private List<String> joinTogether(String code, Long first, Long second) throws Exception {
        clock.barrier = new CyclicBarrier(2);
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<String> one = executor.submit(() -> join(first, code));
            Future<String> two = executor.submit(() -> join(second, code));
            return List.of(one.get(TIMEOUT_SECONDS, TimeUnit.SECONDS), two.get(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        }
    }

    private String join(Long mno, String code) {
        try {
            return inviteService.join(mno, code).alreadyJoined() ? "ALREADY_JOINED" : "JOINED";
        } catch (BusinessException e) {
            return e.getResCode().name();
        }
    }

    private Long member() {
        Member member = Member.newUser("race-" + UUID.randomUUID() + "@example.com", HASH, "동시참여");
        memberDao.insert(member);
        memberNos.add(member.getMno());
        return member.getMno();
    }

    /** barrier 가 있으면 시각을 읽는 두 스레드가 서로를 기다렸다가 함께 나간다. */
    static class MeetingClock extends Clock {
        private final Clock delegate;
        private volatile CyclicBarrier barrier;

        MeetingClock(Clock delegate) {
            this.delegate = delegate;
        }

        @Override
        public Instant instant() {
            CyclicBarrier meeting = barrier;
            if (meeting != null) {
                try {
                    meeting.await(TIMEOUT_SECONDS, TimeUnit.SECONDS);
                } catch (Exception e) {
                    throw new IllegalStateException("두 참여 요청이 만나지 못했습니다.", e);
                }
            }
            return delegate.instant();
        }

        @Override
        public ZoneId getZone() {
            return delegate.getZone();
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return delegate.withZone(zone);
        }
    }
}
