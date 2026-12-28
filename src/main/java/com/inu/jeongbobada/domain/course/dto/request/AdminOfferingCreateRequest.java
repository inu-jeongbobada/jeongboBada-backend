package com.inu.jeongbobada.domain.course.dto.request;

import com.inu.jeongbobada.domain.course.enums.CourseType;
import com.inu.jeongbobada.domain.course.enums.Credits;
import com.inu.jeongbobada.domain.course.enums.EvaluationType;
import com.inu.jeongbobada.domain.course.enums.Grade;
import com.inu.jeongbobada.domain.course.enums.IsOnline;
import com.inu.jeongbobada.domain.course.enums.Semester;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// 학기·분반 한 건. 성적평가와 수업 방식은 자료에 없는 학기가 있어 비울 수 있다
public record AdminOfferingCreateRequest(
    @NotNull(message = "교수를 선택해주세요.")
    Long professorId,

    @NotNull(message = "연도를 입력해주세요.")
    @Min(value = 2000, message = "연도는 2000 이상이어야 합니다.")
    @Max(value = 2100, message = "연도는 2100 이하여야 합니다.")
    Integer academicYear,

    @NotNull(message = "학기를 선택해주세요.")
    Semester semester,

    @Schema(description = "학수번호 뒤 3자리", example = "001", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "분반을 입력해주세요.")
    @Pattern(regexp = "\\d{3}", message = "분반은 숫자 3자리여야 합니다.")
    String section,

    @NotNull(message = "학년을 선택해주세요.")
    Grade grade,

    @NotNull(message = "학점을 선택해주세요.")
    Credits credits,

    @Schema(example = "화 1-2A / 수 7-8A", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "강의 시간을 입력해주세요.")
    @Size(max = 255, message = "강의 시간은 255자 이하여야 합니다.")
    String courseTime,

    @NotNull(message = "이수 구분을 선택해주세요.")
    CourseType courseType,

    EvaluationType evaluationType,

    IsOnline isOnline
) {
}
