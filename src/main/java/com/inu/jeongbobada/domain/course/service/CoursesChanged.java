package com.inu.jeongbobada.domain.course.service;

// 관리자가 과목이나 개설 정보를 바꿨을 때 발행한다 (인기 강의 캐시를 비우는 용도)
public record CoursesChanged() {
}
