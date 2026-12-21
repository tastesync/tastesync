package com.ssafy.tastesync.model.dao;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.tastesync.model.dto.Post;
import com.ssafy.tastesync.model.dto.PostDetailRow;
import com.ssafy.tastesync.model.dto.PostSummaryRow;

/**
 * 게시글 (설계 그림 3-13). 조회는 삭제된 글을 뺀다. 탈퇴용 메서드 두 개만 삭제된 글도 포함한다.
 */
@Mapper
public interface PostDao {

    /**
     * 목록 한 페이지. 최신순.
     * @param keyword 제목 검색어. null 이면 조건 없음
     */
    List<PostSummaryRow> findPage(@Param("keyword") String keyword, @Param("size") int size,
                                  @Param("offset") int offset);

    /** findPage 와 같은 조건의 전체 개수. */
    long count(@Param("keyword") String keyword);

    /** 작성자 이름까지. 없거나 삭제됐으면 null. */
    PostDetailRow findDetail(Long postId);

    /**
     * 글을 잠그고 읽는다(FOR UPDATE). 없거나 삭제됐으면 null.
     * 같은 글을 동시에 고쳐도 이전 사진 경로를 정확히 알아야 파일이 남지 않으므로, 수정·삭제는 이 메서드로 읽는다.
     */
    Post lockById(Long postId);

    /** 성공하면 post.postId 에 새 번호가 채워진다. */
    int insert(Post post);

    /** 제목, 본문, 사진 경로, 스냅샷을 바꾼다. */
    int update(Post post);

    /** deleted_at 을 기록하고 사진 경로를 비운다(파일도 지우므로). 이미 삭제된 글이면 0. */
    int softDelete(Long postId);

    /** 이 회원의 사진 있는 글을 잠그고 사진 경로만 읽는다. 삭제된 글도 포함한다. (탈퇴) */
    List<String> lockImagePathsByMno(Long mno);

    /** 이 회원의 글을 실제로 지운다. 삭제된 글도 회원을 참조하므로 함께 지운다. (탈퇴) */
    int deleteByMno(Long mno);
}
