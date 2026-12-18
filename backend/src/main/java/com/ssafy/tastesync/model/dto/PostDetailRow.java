package com.ssafy.tastesync.model.dto;

import java.time.LocalDateTime;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 게시글 상세. posts, members 조인 결과. tripSnapshot 은 JSON 문자열 그대로다.
 */
@Getter
@Setter
@NoArgsConstructor
public class PostDetailRow {

    private Long postId;
    private String title;
    private String content;
    private Long authorMno;
    private String authorName;
    private String imagePath;
    private String tripSnapshot;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
