package com.ssafy.tastesync.model.dao;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.tastesync.model.dto.Member;

@Mapper
public interface MemberDao {

    Member findById(Long mno);

    /** email 은 소문자로 정규화한 값을 넘긴다. */
    Member findByEmail(String email);

    boolean existsByEmail(String email);

    /** 성공하면 member.mno 에 새 회원 번호가 채워진다. */
    int insert(Member member);

    /** 이름만 바꾼다. updated_at 은 DB 가 갱신한다. */
    int updateName(@Param("mno") Long mno, @Param("name") String name);

    /** passwordHash 는 인코딩한 값을 넘긴다. */
    int updatePassword(@Param("mno") Long mno, @Param("passwordHash") String passwordHash);
}
