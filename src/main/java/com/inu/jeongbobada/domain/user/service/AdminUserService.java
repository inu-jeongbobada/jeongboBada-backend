package com.inu.jeongbobada.domain.user.service;

import com.inu.jeongbobada.domain.user.dto.AdminUserResponse;
import com.inu.jeongbobada.domain.user.entity.MemberStatus;
import com.inu.jeongbobada.domain.user.entity.User;
import com.inu.jeongbobada.domain.user.exception.UserErrorCode;
import com.inu.jeongbobada.domain.user.repository.UserRepository;
import com.inu.jeongbobada.global.common.LikePattern;
import com.inu.jeongbobada.global.common.PageResponse;
import com.inu.jeongbobada.global.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

// 관리자 회원 관리 (#223)
@Service
@RequiredArgsConstructor
public class AdminUserService {

    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public PageResponse<AdminUserResponse> getUsers(String keyword, @Nullable MemberStatus status, int page, int size) {
        LocalDateTime now = LocalDateTime.now();
        return PageResponse.from(userRepository.searchForAdmin(
            LikePattern.escape(keyword.strip()),
            EmailNormalizer.normalize(keyword),
            status == null ? "" : status.name(),
            now,
            PageRequest.of(page, size)
        ).map(row -> AdminUserResponse.of(row, now)));
    }

    @Transactional(readOnly = true)
    public AdminUserResponse getUser(Long userId) {
        return userRepository.findForAdmin(userId)
            .map(row -> AdminUserResponse.of(row, LocalDateTime.now()))
            .orElseThrow(() -> new BusinessException(UserErrorCode.USER_NOT_FOUND));
    }

    // 로그인 실패 기록과 겹치지 않게 행을 잠근다. 잠기지 않은 회원이면 실패 횟수만 초기화된다
    @Transactional
    public void unlock(Long userId) {
        User user = userRepository.findByIdForUpdate(userId)
            .orElseThrow(() -> new BusinessException(UserErrorCode.USER_NOT_FOUND));
        user.clearLoginFailures();
    }
}
