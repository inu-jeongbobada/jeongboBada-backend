package com.inu.jeongbobada.domain.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record PasswordResetVerifyCodeRequest(
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "학번은 필수입니다.")
    @Pattern(regexp = "\\d{9}", message = "학번은 숫자 9자리여야 합니다.")
    String studentId,

    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "인증코드는 필수입니다.")
    @Pattern(regexp = "\\d{6}", message = "인증코드는 숫자 6자리여야 합니다.")
    String code
) {
}
