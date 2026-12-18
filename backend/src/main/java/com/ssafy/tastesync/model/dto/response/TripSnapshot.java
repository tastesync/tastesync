package com.ssafy.tastesync.model.dto.response;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 게시글에 저장하는 공개용 일정. posts.trip_snapshot 에 이 모양 그대로 JSON 으로 들어간다.
 * 로그인 없이 보이므로 메모, 비용, 참여자, 선호는 넣지 않는다.
 * 필드 이름을 바꾸면 이미 저장한 글을 읽지 못하므로 바꾸지 않는다.
 * capturedAt: 일정을 복사한 시각. 글만 고치면 그대로이고, 여행을 다시 고르면 바뀐다. (화면 S07-c "저장 시점")
 */
public record TripSnapshot(String title, LocalDate startDate, LocalDate endDate, LocalDateTime capturedAt,
                           List<SnapshotDay> days) {
}
