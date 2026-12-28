package com.inu.jeongbobada.domain.course.exception;

import com.inu.jeongbobada.global.exception.code.BaseErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum CourseErrorCode implements BaseErrorCode {

    COURSE_NOT_FOUND(HttpStatus.NOT_FOUND, "COURSE_NOT_FOUND", "과목을 찾을 수 없습니다."),
    COURSE_OFFERING_NOT_FOUND(HttpStatus.NOT_FOUND, "COURSE_OFFERING_NOT_FOUND", "해당 교수가 개설한 과목이 아닙니다."),
    // 관리자가 학기·분반을 수정할 때
    OFFERING_NOT_FOUND(HttpStatus.NOT_FOUND, "OFFERING_NOT_FOUND", "개설 정보를 찾을 수 없습니다."),
    DUPLICATE_COURSE_CODE(HttpStatus.CONFLICT, "DUPLICATE_COURSE_CODE", "이미 등록된 과목 코드입니다."),
    DUPLICATE_COURSE_OFFERING(HttpStatus.CONFLICT, "DUPLICATE_COURSE_OFFERING", "같은 과목·교수·학기·분반이 이미 등록되어 있습니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;

    CourseErrorCode(HttpStatus httpStatus, String code, String message) {
        this.httpStatus = httpStatus;
        this.code = code;
        this.message = message;
    }
}
