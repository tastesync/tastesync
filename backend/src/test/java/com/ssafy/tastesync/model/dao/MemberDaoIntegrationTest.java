package com.ssafy.tastesync.model.dao;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.tastesync.model.dto.Member;
import com.ssafy.tastesync.model.dto.enums.MemberRole;

/**
 * 로컬 MySQL tastesync_test DB 에서 Mapper XML 과 컬럼 매핑을 확인한다. 각 테스트는 롤백된다.
 * 실행 전: tastesync_test 에 schema.sql 의 members 테이블, .env 의 DB_USERNAME·DB_PASSWORD.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MemberDaoIntegrationTest {

    @Autowired
    private MemberDao memberDao;

    @Test
    void insert_thenFind_mapsAllColumns() {
        Member member = Member.newUser("dao-test@example.com", "$2a$10$dummyhashdummyhashdummyhashdummyhashdummyhashdummyha", "테스트");

        assertThat(memberDao.insert(member)).isEqualTo(1);
        assertThat(member.getMno()).isNotNull();

        Member found = memberDao.findByEmail("dao-test@example.com");
        assertThat(found.getMno()).isEqualTo(member.getMno());
        assertThat(found.getPasswordHash()).isEqualTo(member.getPasswordHash());
        assertThat(found.getRole()).isEqualTo(MemberRole.USER);
        assertThat(found.getCreatedAt()).isNotNull();
        assertThat(memberDao.findById(member.getMno()).getEmail()).isEqualTo("dao-test@example.com");
        assertThat(memberDao.existsByEmail("dao-test@example.com")).isTrue();
        assertThat(memberDao.existsByEmail("none@example.com")).isFalse();
    }

    @Test
    void updateNameAndPassword_changeOnlyThatColumn() {
        Member member = Member.newUser("dao-update@example.com", "$2a$10$oldhasholdhasholdhasholdhasholdhasholdhasholdhashold1", "이전이름");
        memberDao.insert(member);
        String newHash = "$2a$10$newhashnewhashnewhashnewhashnewhashnewhashnewhashnew1";

        assertThat(memberDao.updateName(member.getMno(), "새이름")).isEqualTo(1);
        assertThat(memberDao.updatePassword(member.getMno(), newHash)).isEqualTo(1);

        Member found = memberDao.findById(member.getMno());
        assertThat(found.getName()).isEqualTo("새이름");
        assertThat(found.getPasswordHash()).isEqualTo(newHash);
        assertThat(found.getEmail()).isEqualTo("dao-update@example.com");
        assertThat(memberDao.updateName(-1L, "없음")).isZero();
    }
}
