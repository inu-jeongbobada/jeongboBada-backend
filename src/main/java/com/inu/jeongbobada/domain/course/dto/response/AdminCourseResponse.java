package com.inu.jeongbobada.domain.course.dto.response;

import com.inu.jeongbobada.domain.course.entity.Course;
import com.inu.jeongbobada.domain.course.entity.CourseOffering;

import java.util.List;

// 관리자 강의 관리의 과목 한 건. offerings는 지난 학기를 포함한 모든 분반이고 최근 학기부터다
public record AdminCourseResponse(
    Long courseId,
    String courseCode,
    String courseName,
    String courseDetail,
    boolean hidden,
    List<CourseOfferingResDto> offerings
) {
    public static AdminCourseResponse of(Course course, List<CourseOffering> offerings) {
        return new AdminCourseResponse(
            course.getCourseId(),
            course.getCourseCode(),
            course.getCourseName(),
            course.getCourseDetail(),
            course.isHidden(),
            offerings.stream().map(CourseOfferingResDto::from).toList()
        );
    }
}
