package com.ssafy.tastesync.model.dto;

import java.time.LocalDateTime;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 게시글 목록 한 줄. posts, members 조인 결과.
 */
@Getter
@Setter
@NoArgsConstructor
public class PostSummaryRow {

    private Long postId;
    private String title;
    private String authorName;
    private String imagePath;
    private boolean hasTrip;
    private LocalDateTime createdAt;
}
