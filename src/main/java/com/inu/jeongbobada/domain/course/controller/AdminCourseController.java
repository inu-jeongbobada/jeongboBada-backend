package com.inu.jeongbobada.domain.course.controller;

import com.inu.jeongbobada.domain.course.dto.request.AdminCourseCreateRequest;
import com.inu.jeongbobada.domain.course.dto.request.AdminCourseUpdateRequest;
import com.inu.jeongbobada.domain.course.dto.request.AdminOfferingCreateRequest;
import com.inu.jeongbobada.domain.course.dto.request.AdminOfferingUpdateRequest;
import com.inu.jeongbobada.domain.course.dto.response.AdminCourseResponse;
import com.inu.jeongbobada.domain.course.dto.response.CourseOfferingResDto;
import com.inu.jeongbobada.domain.course.service.AdminCourseService;
import com.inu.jeongbobada.global.common.ApiResponse;
import com.inu.jeongbobada.global.common.PageResponse;
import com.inu.jeongbobada.global.config.OpenApiConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// 관리자 강의 관리 (#221). /api/admin/** 는 SecurityConfig에서 ADMIN만 허용한다
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminCourseController {

    private final AdminCourseService adminCourseService;

    @Operation(summary = "관리자 강의 목록", description = "숨긴 과목도 포함. 과목 하나에 모든 학기·분반이 들어 있고 과목명순이다. keyword는 과목명·교수명 부분 일치")
    @GetMapping("/courses")
    public ResponseEntity<ApiResponse<PageResponse<AdminCourseResponse>>> getCourses(
        @RequestParam(defaultValue = "") @Size(max = 50, message = "검색어는 50자 이하여야 합니다.") String keyword,
        @RequestParam(defaultValue = "0") @Min(value = 0, message = "페이지 번호는 0 이상이어야 합니다.")
        @Max(value = 10_000, message = "페이지 번호는 10000 이하여야 합니다.") int page,
        @RequestParam(defaultValue = "20") @Min(value = 1, message = "페이지 크기는 1 이상이어야 합니다.")
        @Max(value = 50, message = "페이지 크기는 50 이하여야 합니다.") int size
    ) {
        ApiResponse<PageResponse<AdminCourseResponse>> response =
            ApiResponse.ok(adminCourseService.getCourses(keyword, page, size));
        return ResponseEntity.status(response.httpStatus()).body(response);
    }

    @Operation(summary = "과목 등록", description = "과목과 첫 학기·분반을 함께 등록한다")
    @PostMapping("/courses")
    public ResponseEntity<ApiResponse<AdminCourseResponse>> createCourse(@Valid @RequestBody AdminCourseCreateRequest request) {
        ApiResponse<AdminCourseResponse> response = ApiResponse.created(adminCourseService.createCourse(request));
        return ResponseEntity.status(response.httpStatus()).body(response);
    }

    @Operation(summary = "과목 수정·숨김", description = "보낸 값만 바꾼다. hidden=true면 사용자 화면에서 숨기고, 후기와 학습자료는 지우지 않는다")
    @PatchMapping("/courses/{courseId}")
    public ResponseEntity<ApiResponse<Void>> updateCourse(
        @PathVariable Long courseId,
        @Valid @RequestBody AdminCourseUpdateRequest request
    ) {
        adminCourseService.updateCourse(courseId, request);

        ApiResponse<Void> response = ApiResponse.ok(null);
        return ResponseEntity.status(response.httpStatus()).body(response);
    }

    @Operation(summary = "학기·분반 추가")
    @PostMapping("/courses/{courseId}/offerings")
    public ResponseEntity<ApiResponse<CourseOfferingResDto>> addOffering(
        @PathVariable Long courseId,
        @Valid @RequestBody AdminOfferingCreateRequest request
    ) {
        ApiResponse<CourseOfferingResDto> response = ApiResponse.created(adminCourseService.addOffering(courseId, request));
        return ResponseEntity.status(response.httpStatus()).body(response);
    }

    @Operation(summary = "학기·분반 수정", description = "보낸 값만 바꾼다")
    @PatchMapping("/course-offerings/{offeringId}")
    public ResponseEntity<ApiResponse<Void>> updateOffering(
        @PathVariable Long offeringId,
        @Valid @RequestBody AdminOfferingUpdateRequest request
    ) {
        adminCourseService.updateOffering(offeringId, request);

        ApiResponse<Void> response = ApiResponse.ok(null);
        return ResponseEntity.status(response.httpStatus()).body(response);
    }
}
