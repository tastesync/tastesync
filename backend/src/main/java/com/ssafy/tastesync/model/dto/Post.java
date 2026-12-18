package com.ssafy.tastesync.model.dto;

import java.time.LocalDateTime;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * posts 테이블. 여행을 참조하지 않고 저장 시점의 공개용 일정(tripSnapshot, JSON 문자열)만 갖는다.
 * imagePath 는 upload.dir 기준 상대 경로다. deletedAt 이 있으면 삭제된 글이다.
 */
@Getter
@Setter
@NoArgsConstructor
public class Post {

    private Long postId;
    private Long mno;
    private String title;
    private String content;
    private String imagePath;
    private String tripSnapshot;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;

    public static Post newPost(Long mno, String title, String content, String imagePath, String tripSnapshot) {
        Post post = new Post();
        post.setMno(mno);
        post.setTitle(title);
        post.setContent(content);
        post.setImagePath(imagePath);
        post.setTripSnapshot(tripSnapshot);
        return post;
    }

    public boolean isWrittenBy(Long memberNo) {
        return mno.equals(memberNo);
    }
}
