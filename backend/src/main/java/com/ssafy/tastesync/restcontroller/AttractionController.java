package com.ssafy.tastesync.restcontroller;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.tastesync.common.ApiResponse;
import com.ssafy.tastesync.common.PageResponse;
import com.ssafy.tastesync.model.dto.request.AttractionSearchRequest;
import com.ssafy.tastesync.model.dto.response.AttractionDetailResponse;
import com.ssafy.tastesync.model.dto.response.AttractionSummaryResponse;
import com.ssafy.tastesync.model.service.AttractionService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "F02 관광지")
@RestController
@RequestMapping("/api/attractions")
@RequiredArgsConstructor
public class AttractionController {

    private final AttractionService attractionService;

    @Operation(summary = "관광지 검색", description = "로그인 없이. 시도 필수(없으면 C001), 구군만 오거나 없는 지역 G002. "
            + "page 는 1부터, size 는 최대 50 (넘으면 50). 관광지 번호 순")
    @GetMapping
    public ApiResponse<PageResponse<AttractionSummaryResponse>> search(
            @Valid @ParameterObject AttractionSearchRequest request) {
        return ApiResponse.success(attractionService.search(request));
    }

    @Operation(summary = "관광지 상세", description = "로그인 없이. 대표 이미지·소개·관심 분야 태그·기본 체류 시간·추정 비용. "
            + "시범 지역(제주) 밖은 체류 시간과 비용이 null. 없는 관광지 G001")
    @GetMapping("/{attractionNo}")
    public ApiResponse<AttractionDetailResponse> getDetail(@PathVariable Long attractionNo) {
        return ApiResponse.success(attractionService.getDetail(attractionNo));
    }
}
