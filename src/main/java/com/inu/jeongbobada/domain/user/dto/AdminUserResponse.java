package com.inu.jeongbobada.domain.user.dto;

import com.inu.jeongbobada.domain.user.entity.MemberStatus;
import com.inu.jeongbobada.domain.user.entity.User;
import org.jspecify.annotations.Nullable;

import java.time.LocalDateTime;

// 관리자 회원 목록 한 줄이자 상세 (#223). 학번과 이메일은 가려서 준다.
// 후기는 익명이라 개수만 주고 어떤 후기를 썼는지는 주지 않는다. lockedUntil은 지금 잠긴 회원만 있다
public record AdminUserResponse(
    Long userId,
    String nickname,
    String studentId,
    @Nullable String email,
    MemberStatus status,
    LocalDateTime joinedAt,
    long reviewCount,
    long materialCount,
    @Nullable LocalDateTime lockedUntil
) {
    public static AdminUserResponse of(AdminUserRow row, LocalDateTime now) {
        User user = row.user();
        MemberStatus status = MemberStatus.of(user, now);
        return new AdminUserResponse(
            user.getUserId(),
            user.getNickname(),
            maskStudentId(user.getStudentId()),
            maskEmail(user.getEmail()),
            status,
            user.getCreatedAt(),
            row.reviewCount(),
            row.materialCount(),
            status == MemberStatus.LOCKED ? user.getLoginLockedUntil() : null
        );
    }

    // 202212312 → 2022***12
    static String maskStudentId(String studentId) {
        if (studentId.length() <= 6) {
            return "*".repeat(studentId.length());
        }
        return studentId.substring(0, 4) + "*".repeat(studentId.length() - 6) + studentId.substring(studentId.length() - 2);
    }

    // coral@inu.ac.kr → co***@inu.ac.kr. 별 개수를 고정해서 아이디 길이도 알 수 없게 한다
    static @Nullable String maskEmail(@Nullable String email) {
        if (email == null) {
            return null;
        }
        int at = email.lastIndexOf('@');
        String local = email.substring(0, at);
        String visible = local.length() > 2 ? local.substring(0, 2) : local.substring(0, 1);
        return visible + "***" + email.substring(at);
    }
}
