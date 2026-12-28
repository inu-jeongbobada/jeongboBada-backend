package com.inu.jeongbobada.domain.course.entity;

import com.inu.jeongbobada.domain.course.enums.*;
import com.inu.jeongbobada.domain.professor.entity.Professor;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 특정 학년도/학기에 특정 교수가 개설한 분반 한 건.
// 분반(학수번호 뒷자리)은 학기마다 재배정돼서 그 학기 안에서만 의미가 있다. 그래서 후기는 분반이 아니라 과목+교수에 연결한다.
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(
    name = "COURSE_OFFERING",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "UK_COURSE_OFFERING",
            columnNames = {"COURSE_ID", "PROFESSOR_ID", "ACADEMIC_YEAR", "SEMESTER", "SECTION"}
        )
    }
)
public class CourseOffering {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "COURSE_OFFERING_ID")
    private Long courseOfferingId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "COURSE_ID", nullable = false)
    private Course course;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "PROFESSOR_ID", nullable = false)
    private Professor professor;

    @Column(name = "ACADEMIC_YEAR", nullable = false)
    private Integer academicYear;

    @Enumerated(EnumType.STRING)
    @Column(name = "SEMESTER", nullable = false)
    private Semester semester;

    // 학수번호 뒤 3자리. 앞자리 0을 유지하려고 문자열로 저장한다 (예: "001")
    @Column(name = "SECTION", nullable = false, length = 3)
    private String section;

    @Enumerated(EnumType.STRING)
    @Column(name = "GRADE", nullable = false)
    private Grade grade;

    @Enumerated(EnumType.STRING)
    @Column(name = "CREDITS", nullable = false)
    private Credits credits;

    @Column(name = "COURSE_TIME", nullable = false)
    private String courseTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "COURSE_TYPE", nullable = false)
    private CourseType courseType;

    @Enumerated(EnumType.STRING)
    // 2024년까지의 강의 자료에는 성적평가와 수업 방식이 없는 학기가 있어 nullable 허용
    @Column(name = "EVALUATION_TYPE")
    private EvaluationType evaluationType;

    @Enumerated(EnumType.STRING)
    @Column(name = "IS_ONLINE")
    private IsOnline isOnline;

    // 지난 학기 개설이면 false. 강의 목록은 이 값으로 숨기지 않고 지난 학기 강의도 보여준다.
    @Column(name = "ACTIVE", nullable = false)
    private boolean active;

    public CourseOffering(
            Course course,
            Professor professor,
            Integer academicYear,
            Semester semester,
            String section,
            Grade grade,
            Credits credits,
            String courseTime,
            CourseType courseType,
            EvaluationType evaluationType,
            IsOnline isOnline
    ) {
        this.course = course;
        this.professor = professor;
        this.academicYear = academicYear;
        this.semester = semester;
        this.section = section;
        this.grade = grade;
        this.credits = credits;
        this.courseTime = courseTime;
        this.courseType = courseType;
        this.evaluationType = evaluationType;
        this.isOnline = isOnline;
        this.active = true;
    }

    public void updateFromImport(
            Grade grade,
            Credits credits,
            String courseTime,
            CourseType courseType,
            EvaluationType evaluationType,
            IsOnline isOnline
    ) {
        this.grade = grade;
        this.credits = credits;
        this.courseTime = courseTime;
        this.courseType = courseType;
        this.evaluationType = evaluationType;
        this.isOnline = isOnline;
        this.active = true;
    }

    public void update(
            Professor professor,
            Integer academicYear,
            Semester semester,
            String section,
            Grade grade,
            Credits credits,
            String courseTime,
            CourseType courseType,
            EvaluationType evaluationType,
            IsOnline isOnline
    ) {
        this.professor = professor;
        this.academicYear = academicYear;
        this.semester = semester;
        this.section = section;
        this.grade = grade;
        this.credits = credits;
        this.courseTime = courseTime;
        this.courseType = courseType;
        this.evaluationType = evaluationType;
        this.isOnline = isOnline;
    }

    public void changeActive(boolean active) {
        this.active = active;
    }

    public void deactivate() {
        this.active = false;
    }
}
