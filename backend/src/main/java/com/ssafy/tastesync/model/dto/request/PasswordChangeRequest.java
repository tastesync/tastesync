package com.ssafy.tastesync.model.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 비밀번호 변경. 현재 비밀번호가 맞아야 바꿀 수 있다. (틀리면 M003)
 */
public record PasswordChangeRequest(
        @NotBlank String currentPassword,
        @NotBlank @Size(min = 8, max = 64) String newPassword) {
}
