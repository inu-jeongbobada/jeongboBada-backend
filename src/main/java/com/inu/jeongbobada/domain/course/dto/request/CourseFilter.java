package com.inu.jeongbobada.domain.course.dto.request;

import com.inu.jeongbobada.domain.course.enums.CourseType;
import com.inu.jeongbobada.domain.course.enums.Credits;
import com.inu.jeongbobada.domain.course.enums.Grade;
import jakarta.validation.constraints.Positive;

public record CourseFilter(
    Grade grade,
    CourseType category,
    Credits credit,
    @Positive Long professorId
) {}
