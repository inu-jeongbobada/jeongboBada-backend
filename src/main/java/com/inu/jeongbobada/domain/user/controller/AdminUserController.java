package com.inu.jeongbobada.domain.user.controller;

import com.inu.jeongbobada.domain.user.dto.AdminUserResponse;
import com.inu.jeongbobada.domain.user.entity.MemberStatus;
import com.inu.jeongbobada.domain.user.service.AdminUserService;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// 관리자 회원 관리 (#223). /api/admin/** 는 SecurityConfig에서 ADMIN만 허용한다
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminUserService adminUserService;

    @Operation(summary = "관리자 회원 목록", description = "최근 가입순. keyword는 닉네임은 부분 일치, 학번·이메일은 전체가 같을 때만 찾는다. 학번과 이메일은 가려서 준다")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<AdminUserResponse>>> getUsers(
        @RequestParam(defaultValue = "") @Size(max = 100, message = "검색어는 100자 이하여야 합니다.") String keyword,
        @RequestParam(required = false) MemberStatus status,
        @RequestParam(defaultValue = "0") @Min(value = 0, message = "페이지 번호는 0 이상이어야 합니다.")
        @Max(value = 10_000, message = "페이지 번호는 10000 이하여야 합니다.") int page,
        @RequestParam(defaultValue = "20") @Min(value = 1, message = "페이지 크기는 1 이상이어야 합니다.")
        @Max(value = 50, message = "페이지 크기는 50 이하여야 합니다.") int size
    ) {
        ApiResponse<PageResponse<AdminUserResponse>> response =
            ApiResponse.ok(adminUserService.getUsers(keyword, status, page, size));
        return ResponseEntity.status(response.httpStatus()).body(response);
    }

    @Operation(summary = "관리자 회원 상세")
    @GetMapping("/{userId}")
    public ResponseEntity<ApiResponse<AdminUserResponse>> getUser(@PathVariable Long userId) {
        ApiResponse<AdminUserResponse> response = ApiResponse.ok(adminUserService.getUser(userId));
        return ResponseEntity.status(response.httpStatus()).body(response);
    }

    @Operation(summary = "로그인 잠금 해제", description = "잠금을 풀고 로그인 실패 횟수를 0으로 되돌린다")
    @PostMapping("/{userId}/unlock")
    public ResponseEntity<ApiResponse<Void>> unlock(@PathVariable Long userId) {
        adminUserService.unlock(userId);

        ApiResponse<Void> response = ApiResponse.ok(null);
        return ResponseEntity.status(response.httpStatus()).body(response);
    }
}
