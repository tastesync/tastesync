package com.ssafy.tastesync.common;

import java.util.List;

/**
 * 페이징 목록 응답. page 는 1부터 센다.
 */
public record PageResponse<T>(List<T> items, int page, int size, long totalCount) {

    public static <T> PageResponse<T> of(List<T> items, int page, int size, long totalCount) {
        return new PageResponse<>(items, page, size, totalCount);
    }
}
