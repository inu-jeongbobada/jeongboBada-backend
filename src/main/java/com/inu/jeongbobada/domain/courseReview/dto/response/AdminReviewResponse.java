package com.inu.jeongbobada.domain.courseReview.dto.response;

import com.inu.jeongbobada.domain.course.enums.Semester;
import com.inu.jeongbobada.domain.courseReview.entity.CourseReview;
import com.inu.jeongbobada.domain.courseReview.enums.AcademicYear;
import com.inu.jeongbobada.domain.courseReview.enums.Rating;

import java.time.LocalDateTime;

// 관리자 후기 목록 한 줄. 후기는 익명이라 관리자에게도 작성자 정보를 주지 않는다 (#222)
public record AdminReviewResponse(
    Long reviewId,
    Long courseId,
    String courseName,
    Long professorId,
    String professorName,
    AcademicYear academicYear,
    Semester semester,
    Rating rating,
    String content,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {
    public static AdminReviewResponse from(CourseReview review) {
        return new AdminReviewResponse(
            review.getReviewId(),
            review.getCourse().getCourseId(),
            review.getCourse().getCourseName(),
            review.getProfessor().getProfessorId(),
            review.getProfessor().getProfessorName(),
            review.getAcademicYear(),
            review.getSemester(),
            review.getRating(),
            review.getContent(),
            review.getCreatedAt(),
            review.getUpdatedAt()
        );
    }
}
