package com.inu.jeongbobada.domain.courseReview.controller;

import com.inu.jeongbobada.domain.course.enums.Semester;
import com.inu.jeongbobada.domain.courseReview.dto.response.AdminReviewResponse;
import com.inu.jeongbobada.domain.courseReview.enums.AcademicYear;
import com.inu.jeongbobada.domain.courseReview.enums.Rating;
import com.inu.jeongbobada.domain.courseReview.service.AdminReviewService;
import com.inu.jeongbobada.global.common.ApiResponse;
import com.inu.jeongbobada.global.common.PageResponse;
import com.inu.jeongbobada.global.config.OpenApiConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// 관리자 후기 관리 (#222). /api/admin/** 는 SecurityConfig에서 ADMIN만 허용한다
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
@RestController
@RequestMapping("/api/admin/reviews")
@RequiredArgsConstructor
public class AdminReviewController {

    private final AdminReviewService adminReviewService;

    @Operation(summary = "관리자 후기 목록", description = "전체 후기를 최신순으로 준다. keyword는 본문 부분 일치. 작성자 정보는 주지 않는다")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<AdminReviewResponse>>> getReviews(
        @RequestParam(defaultValue = "") @Size(max = 50, message = "검색어는 50자 이하여야 합니다.") String keyword,
        @RequestParam(required = false) Long courseId,
        @RequestParam(required = false) AcademicYear academicYear,
        @RequestParam(required = false) Semester semester,
        @RequestParam(required = false) Rating rating,
        @RequestParam(defaultValue = "0") @Min(value = 0, message = "페이지 번호는 0 이상이어야 합니다.")
        @Max(value = 10_000, message = "페이지 번호는 10000 이하여야 합니다.") int page,
        @RequestParam(defaultValue = "20") @Min(value = 1, message = "페이지 크기는 1 이상이어야 합니다.")
        @Max(value = 50, message = "페이지 크기는 50 이하여야 합니다.") int size
    ) {
        ApiResponse<PageResponse<AdminReviewResponse>> response = ApiResponse.ok(
            adminReviewService.getReviews(keyword, courseId, academicYear, semester, rating, page, size));
        return ResponseEntity.status(response.httpStatus()).body(response);
    }

    @Operation(summary = "관리자 후기 삭제")
    @DeleteMapping("/{reviewId}")
    public ResponseEntity<ApiResponse<Void>> deleteReview(@PathVariable Long reviewId) {
        adminReviewService.deleteReview(reviewId);

        ApiResponse<Void> response = ApiResponse.ok(null);
        return ResponseEntity.status(response.httpStatus()).body(response);
    }
}
