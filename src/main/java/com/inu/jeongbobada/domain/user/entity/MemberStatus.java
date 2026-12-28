package com.inu.jeongbobada.domain.user.entity;

import java.time.LocalDateTime;

// 관리자 회원 관리의 상태. 저장하지 않고 가입 승인 상태와 로그인 잠금 시각으로 계산한다 (#223)
public enum MemberStatus {
    PENDING,
    REJECTED,
    LOCKED,
    ACTIVE;

    public static MemberStatus of(User user, LocalDateTime now) {
        return switch (user.getVerificationStatus()) {
            case PENDING -> PENDING;
            case REJECTED -> REJECTED;
            case APPROVED -> user.isLoginLocked(now) ? LOCKED : ACTIVE;
        };
    }
}
