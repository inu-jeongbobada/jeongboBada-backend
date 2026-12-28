package com.inu.jeongbobada.domain.course.controller;
import com.inu.jeongbobada.domain.course.dto.request.CourseFilter;
import com.inu.jeongbobada.domain.course.dto.response.CourseFilterOptionsResDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import com.inu.jeongbobada.domain.course.dto.response.CoursePageResDto;
import com.inu.jeongbobada.global.config.OpenApiConfig;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import com.inu.jeongbobada.domain.course.dto.response.CourseDetailResDto;
import com.inu.jeongbobada.domain.course.service.CourseService;
import com.inu.jeongbobada.domain.course.service.PopularCourseService;
import com.inu.jeongbobada.domain.course.dto.response.PopularCourseResDto;
import java.util.List;
import com.inu.jeongbobada.global.common.ApiResponse;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/courses")
public class CourseController {


    private final CourseService courseService;
    private final PopularCourseService popularCourseService;

    @Operation(summary = "홈 인기 강의 조회")
    @GetMapping("/popular")
    public ResponseEntity<ApiResponse<List<PopularCourseResDto>>> getPopularCourses(
        @RequestParam(defaultValue = "4") @Min(1) @Max(4) int limit
    ) {
        return ResponseEntity.ok(ApiResponse.ok(popularCourseService.getPopularCourses(limit)));
    }


    @Operation(summary = "강의 필터 선택지 조회")
    @GetMapping("/filters")
    public ResponseEntity<ApiResponse<CourseFilterOptionsResDto>> getFilterOptions() {
        return ResponseEntity.ok(ApiResponse.ok(courseService.getFilterOptions()));
    }

    // 과목 목록 조회
    @Operation(summary = "강의 목록 조회 (검색·필터·정렬)")
    @GetMapping
    public ResponseEntity<ApiResponse<CoursePageResDto>> searchCourseList(
        @Valid @ParameterObject @ModelAttribute CourseFilter filter,
        @RequestParam(defaultValue = "")
        @Size(max = 50, message = "검색어는 50자 이하여야 합니다.")
        String keyword,
        @RequestParam(defaultValue = "name")
        @Pattern(
            regexp = "name|rating",
            message = "정렬 기준은 name 또는 rating이어야 합니다."
        )
        String sort,
        @RequestParam(defaultValue = "0")
        // 상한이 없으면 page×size가 int 범위를 넘어 Spring Data가 예외를 던지고 500이 된다
        @Min(value = 0, message = "페이지 번호는 0 이상이어야 합니다.")
        @Max(value = 10_000, message = "페이지 번호는 10000 이하여야 합니다.")
         int page,

        @RequestParam(defaultValue = "10")
        @Min(value = 1, message = "페이지 크기는 1 이상이어야 합니다.")
        @Max(value = 50, message = "페이지 크기는 50 이하여야 합니다.")
         int size
    ) {
        return ResponseEntity.ok(
            ApiResponse.ok(courseService.getCourses(keyword, filter, sort, page, size))
        );
    }


    // 과목 상세 조회
    @Operation(summary = "강의 상세 조회")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "없는 과목 — COURSE_NOT_FOUND",
        content = @Content(mediaType = "application/json", schema = @Schema(ref = OpenApiConfig.ERROR_SCHEMA_REF)))
    @GetMapping("/{courseId}")
    public ResponseEntity<ApiResponse<CourseDetailResDto>> searchCourse(@PathVariable Long courseId) {
        return ResponseEntity.ok(
            ApiResponse.ok(courseService.getCourse(courseId))
        );
    }
}
