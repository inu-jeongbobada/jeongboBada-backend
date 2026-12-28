package com.inu.jeongbobada.domain.course.dto.request;

import com.inu.jeongbobada.domain.course.enums.CourseType;
import com.inu.jeongbobada.domain.course.enums.Credits;
import com.inu.jeongbobada.domain.course.enums.EvaluationType;
import com.inu.jeongbobada.domain.course.enums.Grade;
import com.inu.jeongbobada.domain.course.enums.IsOnline;
import com.inu.jeongbobada.domain.course.enums.Semester;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// 보낸 값만 바꾼다. 없거나 null인 값은 그대로 둔다
public record AdminOfferingUpdateRequest(
    Long professorId,

    @Min(value = 2000, message = "연도는 2000 이상이어야 합니다.")
    @Max(value = 2100, message = "연도는 2100 이하여야 합니다.")
    Integer academicYear,

    Semester semester,

    @Pattern(regexp = "\\d{3}", message = "분반은 숫자 3자리여야 합니다.")
    String section,

    Grade grade,

    Credits credits,

    @Size(max = 255, message = "강의 시간은 255자 이하여야 합니다.")
    @Pattern(regexp = ".*\\S.*", message = "강의 시간은 비울 수 없습니다.")
    String courseTime,

    CourseType courseType,

    EvaluationType evaluationType,

    IsOnline isOnline
) {
}
