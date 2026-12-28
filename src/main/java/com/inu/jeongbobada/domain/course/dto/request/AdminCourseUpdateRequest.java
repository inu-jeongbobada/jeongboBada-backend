package com.inu.jeongbobada.domain.course.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// 보낸 값만 바꾼다. 없거나 null인 값은 그대로 둔다
public record AdminCourseUpdateRequest(
    @Size(max = 100, message = "과목명은 100자 이하여야 합니다.")
    @Pattern(regexp = ".*\\S.*", message = "과목명은 비울 수 없습니다.")
    String courseName,

    @Schema(description = "빈 문자열을 보내면 소개를 지운다")
    @Size(max = 2000, message = "과목 소개는 2000자 이하여야 합니다.")
    String courseDetail,

    @Schema(description = "true면 사용자 화면에서 숨긴다")
    Boolean hidden
) {
}
