package com.inu.jeongbobada.domain.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EmailChangeSendCodeRequest(
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "새 이메일은 필수입니다.")
    @Size(max = 100, message = "이메일은 100자 이하여야 합니다.")
    @Email(regexp = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$", message = "올바른 이메일 형식이 아닙니다.")
    String newEmail
) {
}
