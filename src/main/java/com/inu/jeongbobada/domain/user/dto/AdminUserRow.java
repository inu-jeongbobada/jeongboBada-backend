package com.inu.jeongbobada.domain.user.dto;

import com.inu.jeongbobada.domain.user.entity.User;

// 관리자 회원 조회 쿼리의 결과. 응답으로 내보내지 않는다 (AdminUserResponse로 바꾼다)
public record AdminUserRow(
    User user,
    long reviewCount,
    long materialCount
) {
}
