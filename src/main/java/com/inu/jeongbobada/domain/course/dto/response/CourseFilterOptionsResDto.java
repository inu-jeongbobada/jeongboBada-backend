package com.inu.jeongbobada.domain.course.dto.response;

import com.inu.jeongbobada.domain.course.enums.CourseType;
import com.inu.jeongbobada.domain.course.enums.Credits;
import com.inu.jeongbobada.domain.course.enums.Grade;
import java.util.List;

public record CourseFilterOptionsResDto(
    List<Grade> grades,
    List<CourseType> categories,
    List<Credits> credits,
    List<ProfessorOption> professors
) {
    public record ProfessorOption(Long professorId, String professorName) {}
}
