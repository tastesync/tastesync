package com.ssafy.tastesync.model.service.ai.dto;

/**
 * 후보 권역 하나 (AI 전송용). 한 대안을 한 권역에서 고르고, 부족하면 nearest 권역을 더 쓰게 한다.
 *
 * @param name    R1~R4 (중심 경도 서→동 순)
 * @param nearest 중심이 가장 가까운 다른 권역. 권역이 하나뿐이면 null
 * @param count   이 권역의 후보 수
 */
public record Region(String name, String nearest, int count) {
}
