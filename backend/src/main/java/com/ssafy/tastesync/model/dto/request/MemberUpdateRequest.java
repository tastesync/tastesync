package com.ssafy.tastesync.model.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 내 정보 수정. 이름만 바꿀 수 있다. (이메일·역할은 바꿀 수 없다)
 */
public record MemberUpdateRequest(
        @NotBlank @Size(max = 20) String name) {
}
