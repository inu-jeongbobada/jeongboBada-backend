package com.inu.jeongbobada.domain.course.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// 개설 정보가 없는 과목은 사용자 목록에 나올 수 없어서 첫 학기·분반을 함께 받는다
public record AdminCourseCreateRequest(
    @Schema(description = "분반을 뺀 학수번호", example = "0004264", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "과목 코드를 입력해주세요.")
    @Size(max = 20, message = "과목 코드는 20자 이하여야 합니다.")
    String courseCode,

    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "과목명을 입력해주세요.")
    @Size(max = 100, message = "과목명은 100자 이하여야 합니다.")
    String courseName,

    @Size(max = 2000, message = "과목 소개는 2000자 이하여야 합니다.")
    String courseDetail,

    @NotNull(message = "개설 정보를 입력해주세요.")
    @Valid
    AdminOfferingCreateRequest offering
) {
}
