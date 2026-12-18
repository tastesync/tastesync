package com.ssafy.tastesync.model.dto.request;

import org.springframework.web.multipart.MultipartFile;

import com.ssafy.tastesync.model.dto.enums.EditAction;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 게시글 수정 (multipart 폼).
 * tripId 는 tripAction 이, image 는 imageAction 이 REPLACE 일 때만 쓰고 나머지는 무시한다.
 */
public record PostUpdateRequest(
        @Schema(example = "넷이서 다녀온 서쪽 바다 3박 4일") @NotBlank @Size(max = 100) String title,
        @Schema(example = "둘째 날 바다 앞 카페가 제일 좋았어요.") @NotBlank @Size(max = 5000) String content,
        @Schema(description = "첨부 여행 처리. 없으면 KEEP") EditAction tripAction,
        @Schema(description = "tripAction 이 REPLACE 일 때 필수. 내가 방장인 여행만") Long tripId,
        @Schema(description = "사진 처리. 없으면 KEEP") EditAction imageAction,
        @Schema(description = "imageAction 이 REPLACE 일 때 필수. JPEG·PNG, 5MB 이하") MultipartFile image) {

    public PostUpdateRequest {
        tripAction = tripAction == null ? EditAction.KEEP : tripAction;
        imageAction = imageAction == null ? EditAction.KEEP : imageAction;
    }
}
