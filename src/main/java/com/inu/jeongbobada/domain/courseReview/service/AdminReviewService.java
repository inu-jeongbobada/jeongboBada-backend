package com.inu.jeongbobada.domain.courseReview.service;

import com.inu.jeongbobada.domain.course.enums.Semester;
import com.inu.jeongbobada.domain.courseReview.dto.response.AdminReviewResponse;
import com.inu.jeongbobada.domain.courseReview.entity.CourseReview;
import com.inu.jeongbobada.domain.courseReview.enums.AcademicYear;
import com.inu.jeongbobada.domain.courseReview.enums.Rating;
import com.inu.jeongbobada.domain.courseReview.exception.CourseReviewErrorCode;
import com.inu.jeongbobada.domain.courseReview.repository.CourseReviewRepository;
import com.inu.jeongbobada.global.common.LikePattern;
import com.inu.jeongbobada.global.common.PageResponse;
import com.inu.jeongbobada.global.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// 관리자 후기 관리 (#222)
@Service
@RequiredArgsConstructor
public class AdminReviewService {

    private final CourseReviewRepository courseReviewRepository;
    private final ApplicationEventPublisher events;

    @Transactional(readOnly = true)
    public PageResponse<AdminReviewResponse> getReviews(
        String keyword, Long courseId, AcademicYear academicYear, Semester semester, Rating rating, int page, int size
    ) {
        return PageResponse.from(courseReviewRepository.searchForAdmin(
            LikePattern.escape(keyword.strip()), courseId, academicYear, semester, rating, PageRequest.of(page, size)
        ).map(AdminReviewResponse::from));
    }

    @Transactional
    public void deleteReview(Long reviewId) {
        CourseReview review = courseReviewRepository.findById(reviewId)
            .orElseThrow(() -> new BusinessException(CourseReviewErrorCode.COURSE_REVIEW_NOT_FOUND));
        courseReviewRepository.delete(review);
        events.publishEvent(new CourseReviewsChanged());
    }
}
