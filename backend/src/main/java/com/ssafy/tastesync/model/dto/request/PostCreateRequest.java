package com.ssafy.tastesync.model.dto.request;

import org.springframework.web.multipart.MultipartFile;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 게시글 작성 (multipart 폼). 사진도 여기서 받아야 Swagger 에 파일 입력칸이 생긴다.
 */
public record PostCreateRequest(
        @Schema(example = "넷이서 다녀온 서쪽 바다 3박 4일") @NotBlank @Size(max = 100) String title,
        @Schema(example = "둘째 날 바다 앞 카페가 제일 좋았어요.") @NotBlank @Size(max = 5000) String content,
        @Schema(description = "첨부할 여행. 내가 방장인 여행만. 없으면 첨부하지 않는다") Long tripId,
        @Schema(description = "사진 1장. JPEG·PNG, 5MB 이하. 없거나 빈 파일이면 사진 없음") MultipartFile image) {
}
