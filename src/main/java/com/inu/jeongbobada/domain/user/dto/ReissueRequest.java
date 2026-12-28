package com.inu.jeongbobada.domain.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record ReissueRequest(
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank String refreshToken
) {
}
