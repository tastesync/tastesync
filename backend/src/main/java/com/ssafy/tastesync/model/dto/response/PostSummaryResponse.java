package com.ssafy.tastesync.model.dto.response;

import java.time.LocalDateTime;

import com.ssafy.tastesync.model.dto.PostSummaryRow;

/**
 * 게시글 목록 한 줄. 화면은 imagePath 앞에 /uploads/ 를 붙여 사진을 보여준다. 사진이 없으면 null.
 */
public record PostSummaryResponse(Long postId, String title, String authorName, String imagePath,
                                  boolean hasTrip, LocalDateTime createdAt) {

    public static PostSummaryResponse from(PostSummaryRow row) {
        return new PostSummaryResponse(row.getPostId(), row.getTitle(), row.getAuthorName(), row.getImagePath(),
                row.isHasTrip(), row.getCreatedAt());
    }
}
