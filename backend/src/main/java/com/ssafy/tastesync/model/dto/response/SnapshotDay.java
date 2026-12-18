package com.ssafy.tastesync.model.dto.response;

import java.time.LocalDate;
import java.util.List;

/**
 * 공개용 일정의 일차. 항목이 없는 일차는 places 가 빈 목록이다.
 */
public record SnapshotDay(Integer dayNo, LocalDate date, List<SnapshotPlace> places) {
}
