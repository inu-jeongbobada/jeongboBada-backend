package com.inu.jeongbobada.domain.material.controller;

import com.inu.jeongbobada.domain.material.dto.response.AdminMaterialResponse;
import com.inu.jeongbobada.domain.material.enums.MaterialType;
import com.inu.jeongbobada.domain.material.service.MaterialService;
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

// 관리자 학습자료 관리 (#222). /api/admin/** 는 SecurityConfig에서 ADMIN만 허용한다
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
@RestController
@RequestMapping("/api/admin/materials")
@RequiredArgsConstructor
public class AdminMaterialController {

    private final MaterialService materialService;

    @Operation(summary = "관리자 학습자료 목록", description = "전체 학습자료를 최신순으로 준다. keyword는 제목·작성자 닉네임 부분 일치")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<AdminMaterialResponse>>> getMaterials(
        @RequestParam(defaultValue = "") @Size(max = 50, message = "검색어는 50자 이하여야 합니다.") String keyword,
        @RequestParam(required = false) Long courseId,
        @RequestParam(required = false) MaterialType materialType,
        @RequestParam(defaultValue = "0") @Min(value = 0, message = "페이지 번호는 0 이상이어야 합니다.")
        @Max(value = 10_000, message = "페이지 번호는 10000 이하여야 합니다.") int page,
        @RequestParam(defaultValue = "20") @Min(value = 1, message = "페이지 크기는 1 이상이어야 합니다.")
        @Max(value = 50, message = "페이지 크기는 50 이하여야 합니다.") int size
    ) {
        ApiResponse<PageResponse<AdminMaterialResponse>> response =
            ApiResponse.ok(materialService.getPageForAdmin(keyword, courseId, materialType, page, size));
        return ResponseEntity.status(response.httpStatus()).body(response);
    }

    @Operation(summary = "관리자 학습자료 삭제", description = "첨부 파일도 함께 지운다")
    @DeleteMapping("/{materialId}")
    public ResponseEntity<ApiResponse<Void>> deleteMaterial(@PathVariable Long materialId) {
        materialService.deleteByAdmin(materialId);

        ApiResponse<Void> response = ApiResponse.ok(null);
        return ResponseEntity.status(response.httpStatus()).body(response);
    }
}
