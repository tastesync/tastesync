package com.ssafy.tastesync.model.service;

import com.ssafy.tastesync.common.PageResponse;
import com.ssafy.tastesync.model.dto.request.PostCreateRequest;
import com.ssafy.tastesync.model.dto.request.PostSearchRequest;
import com.ssafy.tastesync.model.dto.request.PostUpdateRequest;
import com.ssafy.tastesync.model.dto.response.PostDetailResponse;
import com.ssafy.tastesync.model.dto.response.PostSummaryResponse;

/**
 * F13 게시판. 빈 사진 파일은 사진이 없는 것으로 본다.
 */
public interface PostService {

    PageResponse<PostSummaryResponse> getPosts(PostSearchRequest condition);

    /** 없거나 삭제된 글이면 P001. */
    PostDetailResponse getDetail(Long postId);

    /** 여행을 첨부하면 내가 방장인 여행이어야 한다(A004). */
    PostDetailResponse create(Long mno, PostCreateRequest request);

    /** 작성자만(A004). REPLACE 인데 바꿀 사진이나 여행이 없으면 C001. */
    PostDetailResponse update(Long mno, Long postId, PostUpdateRequest request);

    /** 작성자만(A004). */
    void delete(Long mno, Long postId);

    /** 회원이 쓴 글을 삭제된 글까지 실제로 지운다. 사진은 커밋된 뒤에 지운다. 탈퇴 트랜잭션 안에서만 부른다. */
    void deleteAllByAuthor(Long mno);
}
