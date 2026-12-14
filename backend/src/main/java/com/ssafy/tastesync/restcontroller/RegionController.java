package com.ssafy.tastesync.restcontroller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.tastesync.common.ApiResponse;
import com.ssafy.tastesync.model.dto.response.ContentTypeResponse;
import com.ssafy.tastesync.model.dto.response.GugunResponse;
import com.ssafy.tastesync.model.dto.response.SidoResponse;
import com.ssafy.tastesync.model.service.RegionService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 관광지 검색 조건에 쓰는 기준 코드. 로그인 없이, 페이징 없이.
 */
@Tag(name = "F02 지역·유형")
@RestController
@RequiredArgsConstructor
public class RegionController {

    private final RegionService regionService;

    @Operation(summary = "시도 목록")
    @GetMapping("/api/regions/sidos")
    public ApiResponse<List<SidoResponse>> getSidos() {
        return ApiResponse.success(regionService.getSidos());
    }

    @Operation(summary = "구군 목록", description = "없는 시도 G002")
    @GetMapping("/api/regions/sidos/{sidoCode}/guguns")
    public ApiResponse<List<GugunResponse>> getGuguns(@PathVariable Integer sidoCode) {
        return ApiResponse.success(regionService.getGuguns(sidoCode));
    }

    @Operation(summary = "관광지 유형 목록")
    @GetMapping("/api/content-types")
    public ApiResponse<List<ContentTypeResponse>> getContentTypes() {
        return ApiResponse.success(regionService.getContentTypes());
    }
}
