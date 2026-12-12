package com.ssafy.tastesync.model.dto.response;

import java.math.BigDecimal;
import java.time.LocalTime;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ssafy.tastesync.model.dto.TripItem;

/**
 * 일정 한 칸. 일정 편집(A), AI 대안·검진·방장 확정(B)이 함께 쓰는 값 객체다. (A 제공, 컨벤션 1절)
 * 필드를 바꾸기 전에 B 에게 먼저 알린다.
 * <p>
 * - itemId: 저장된 항목이면 번호, AI 대안처럼 아직 저장 전이면 null
 * - sortOrder: 일차 안 순서(1부터). 검진 결과가 문제 항목을 가리킬 때 쓴다
 * - 메모와 카카오 장소 ID 는 검진·AI 에 쓰지 않아서 넣지 않는다
 * - 비용은 1인 기준(원), null 이면 미상
 */
public record ScheduleItem(
        Long itemId,
        Integer sortOrder,
        Long attractionNo,
        String placeName,
        String address,
        BigDecimal latitude,
        BigDecimal longitude,
        @JsonFormat(pattern = "HH:mm") LocalTime visitTime,
        Integer stayMinutes,
        Integer cost) {

    public static ScheduleItem from(TripItem item) {
        return new ScheduleItem(item.getItemId(), item.getSortOrder(), item.getAttractionNo(), item.getPlaceName(),
                item.getAddress(), item.getLatitude(), item.getLongitude(), item.getVisitTime(),
                item.getStayMinutes(), item.getCost());
    }
}
