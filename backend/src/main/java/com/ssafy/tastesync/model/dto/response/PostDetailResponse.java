package com.ssafy.tastesync.model.dto.response;

import java.time.LocalDateTime;

import com.ssafy.tastesync.model.dto.PostDetailRow;

/**
 * 게시글 상세. trip 은 저장해 둔 스냅샷이고, 첨부하지 않았으면 null 이다.
 * authorMno 는 화면이 수정·삭제 버튼을 보여줄지 정하는 데 쓴다. 실제 권한은 서버가 검사한다.
 */
public record PostDetailResponse(Long postId, String title, String content, Long authorMno, String authorName,
                                 String imagePath, TripSnapshot trip,
                                 LocalDateTime createdAt, LocalDateTime updatedAt) {

    public static PostDetailResponse of(PostDetailRow row, TripSnapshot trip) {
        return new PostDetailResponse(row.getPostId(), row.getTitle(), row.getContent(), row.getAuthorMno(),
                row.getAuthorName(), row.getImagePath(), trip, row.getCreatedAt(), row.getUpdatedAt());
    }
}
