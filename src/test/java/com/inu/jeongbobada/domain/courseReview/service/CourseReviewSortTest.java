package com.inu.jeongbobada.domain.courseReview.service;

import com.inu.jeongbobada.domain.course.exception.CourseErrorCode;
import com.inu.jeongbobada.domain.course.repository.CourseRepository;
import com.inu.jeongbobada.domain.course.repository.CourseOfferingRepository;
import com.inu.jeongbobada.domain.courseReview.entity.CourseReview;
import com.inu.jeongbobada.domain.courseReview.enums.Rating;
import com.inu.jeongbobada.domain.courseReview.enums.ReviewSort;
import com.inu.jeongbobada.domain.courseReview.repository.CourseReviewRepository;
import com.inu.jeongbobada.domain.professor.repository.ProfessorRepository;
import com.inu.jeongbobada.domain.user.repository.UserRepository;
import com.inu.jeongbobada.global.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class CourseReviewSortTest {
    private final CourseReviewRepository reviews = mock(CourseReviewRepository.class);
    private final CourseRepository courses = mock(CourseRepository.class);
    private final ProfessorRepository professors = mock(ProfessorRepository.class);
    private final CourseReviewService service = new CourseReviewService(
        reviews, courses, mock(CourseOfferingRepository.class), professors, mock(UserRepository.class),
        mock(ApplicationEventPublisher.class));

    // 각 선택이 해당 조회만 실행하고, Repository 결과의 순서를 그대로 보존하는지 확인합니다.
    @ParameterizedTest
    @EnumSource(ReviewSort.class)
    void selectsOnlyRequestedSortAndPreservesOrder(ReviewSort sort) {
        when(courses.existsById(1L)).thenReturn(true);
        when(professors.existsById(2L)).thenReturn(true);
        CourseReview first = mock(CourseReview.class);
        CourseReview second = mock(CourseReview.class);
        when(first.getReviewId()).thenReturn(8L);
        when(first.getRating()).thenReturn(Rating.FIVE);
        when(second.getReviewId()).thenReturn(3L);
        List<CourseReview> result = List.of(first, second);
        switch (sort) {
            case LATEST -> when(reviews.findAllByCourse_CourseIdAndProfessor_ProfessorIdOrderByCreatedAtDescReviewIdDesc(1L, 2L)).thenReturn(result);
            case RECOMMENDED -> when(reviews.findAllByCourse_CourseIdAndProfessor_ProfessorIdOrderByLikeCountDescCreatedAtDescReviewIdDesc(1L, 2L)).thenReturn(result);
            case RATING -> when(reviews.findByCourseAndProfessorOrderByRating(1L, 2L)).thenReturn(result);
        }

        var response = service.getReviews(null, 1L, 2L, sort);
        assertThat(response).extracting(dto -> dto.reviewId()).containsExactly(8L, 3L);
        assertThat(response.getFirst().rating()).isEqualTo(Rating.FIVE);
        switch (sort) {
            case LATEST -> verify(reviews).findAllByCourse_CourseIdAndProfessor_ProfessorIdOrderByCreatedAtDescReviewIdDesc(1L, 2L);
            case RECOMMENDED -> verify(reviews).findAllByCourse_CourseIdAndProfessor_ProfessorIdOrderByLikeCountDescCreatedAtDescReviewIdDesc(1L, 2L);
            case RATING -> verify(reviews).findByCourseAndProfessorOrderByRating(1L, 2L);
        }
        verifyNoMoreInteractions(reviews);
    }

    @Test
    void missingCourseReturnsNotFound() {
        assertThatThrownBy(() -> service.getReviews(null, 1L, 2L, ReviewSort.LATEST))
            .isInstanceOfSatisfying(BusinessException.class,
                ex -> assertThat(ex.getErrorCode()).isEqualTo(CourseErrorCode.COURSE_NOT_FOUND));
        verifyNoInteractions(reviews);
    }

    @Test
    void courseWithoutReviewsReturnsEmptyList() {
        when(courses.existsById(1L)).thenReturn(true);
        when(professors.existsById(2L)).thenReturn(true);
        when(reviews.findByCourseAndProfessorOrderByRating(1L, 2L)).thenReturn(List.of());
        assertThat(service.getReviews(null, 1L, 2L, ReviewSort.RATING)).isEmpty();
    }
}
