package com.inu.jeongbobada.domain.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record LoginRequest(
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "학번을 입력해주세요")
    @Pattern(regexp = "\\d{9}", message = "학번은 숫자 9자리로 입력해주세요")
    String studentId,

    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "비밀번호를 입력해주세요")
    String password
) {
}
