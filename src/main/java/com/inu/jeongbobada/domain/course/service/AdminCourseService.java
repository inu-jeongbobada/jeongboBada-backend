package com.inu.jeongbobada.domain.course.service;

import com.inu.jeongbobada.domain.course.dto.request.AdminCourseCreateRequest;
import com.inu.jeongbobada.domain.course.dto.request.AdminCourseUpdateRequest;
import com.inu.jeongbobada.domain.course.dto.request.AdminOfferingCreateRequest;
import com.inu.jeongbobada.domain.course.dto.request.AdminOfferingUpdateRequest;
import com.inu.jeongbobada.domain.course.dto.response.AdminCourseResponse;
import com.inu.jeongbobada.domain.course.dto.response.CourseOfferingResDto;
import com.inu.jeongbobada.domain.course.entity.Course;
import com.inu.jeongbobada.domain.course.entity.CourseOffering;
import com.inu.jeongbobada.domain.course.enums.Semester;
import com.inu.jeongbobada.domain.course.exception.CourseErrorCode;
import com.inu.jeongbobada.domain.course.repository.CourseOfferingRepository;
import com.inu.jeongbobada.domain.course.repository.CourseRepository;
import com.inu.jeongbobada.domain.professor.entity.Professor;
import com.inu.jeongbobada.domain.professor.exception.ProfessorErrorCode;
import com.inu.jeongbobada.domain.professor.repository.ProfessorRepository;
import com.inu.jeongbobada.global.common.LikePattern;
import com.inu.jeongbobada.global.common.PageResponse;
import com.inu.jeongbobada.global.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// 관리자 강의 관리 (#221). 과목에는 후기와 학습자료가 연결돼 있어 삭제하지 않고 숨긴다
@Service
@RequiredArgsConstructor
public class AdminCourseService {

    private final CourseRepository courseRepository;
    private final CourseOfferingRepository courseOfferingRepository;
    private final ProfessorRepository professorRepository;
    private final ApplicationEventPublisher events;

    @Transactional(readOnly = true)
    public PageResponse<AdminCourseResponse> getCourses(String keyword, int page, int size) {
        String normalizedKeyword = LikePattern.escape(keyword.replaceAll("\\s+", ""));
        Page<Course> courses = courseRepository.searchForAdmin(normalizedKeyword, PageRequest.of(page, size));

        List<Long> courseIds = courses.map(Course::getCourseId).getContent();
        Map<Long, List<CourseOffering>> offerings = courseOfferingRepository.findAllByCourseIdsLatestFirst(courseIds)
            .stream()
            .collect(Collectors.groupingBy(offering -> offering.getCourse().getCourseId()));

        return PageResponse.from(courses.map(course ->
            AdminCourseResponse.of(course, offerings.getOrDefault(course.getCourseId(), List.of()))));
    }

    @Transactional
    public AdminCourseResponse createCourse(AdminCourseCreateRequest request) {
        String courseCode = request.courseCode().strip();
        if (courseRepository.findByCourseCode(courseCode).isPresent()) {
            throw new BusinessException(CourseErrorCode.DUPLICATE_COURSE_CODE);
        }
        Professor professor = findProfessor(request.offering().professorId());

        Course course = courseRepository.save(
            new Course(request.courseName().strip(), courseCode, blankToNull(request.courseDetail())));
        CourseOffering offering = saveOffering(course, professor, request.offering());
        events.publishEvent(new CoursesChanged());
        return AdminCourseResponse.of(course, List.of(offering));
    }

    @Transactional
    public void updateCourse(Long courseId, AdminCourseUpdateRequest request) {
        Course course = findCourse(courseId);
        course.updateDetail(
            request.courseName() != null ? request.courseName().strip() : course.getCourseName(),
            request.courseDetail() != null ? blankToNull(request.courseDetail()) : course.getCourseDetail()
        );
        if (request.hidden() != null) {
            course.changeHidden(request.hidden());
        }
        events.publishEvent(new CoursesChanged());
    }

    @Transactional
    public CourseOfferingResDto addOffering(Long courseId, AdminOfferingCreateRequest request) {
        Course course = findCourse(courseId);
        Professor professor = findProfessor(request.professorId());
        if (courseOfferingRepository.existsByCourse_CourseIdAndProfessor_ProfessorIdAndAcademicYearAndSemesterAndSection(
            courseId, professor.getProfessorId(), request.academicYear(), request.semester(), request.section())) {
            throw new BusinessException(CourseErrorCode.DUPLICATE_COURSE_OFFERING);
        }

        CourseOffering offering = saveOffering(course, professor, request);
        events.publishEvent(new CoursesChanged());
        return CourseOfferingResDto.from(offering);
    }

    @Transactional
    public void updateOffering(Long offeringId, AdminOfferingUpdateRequest request) {
        CourseOffering offering = courseOfferingRepository.findById(offeringId)
            .orElseThrow(() -> new BusinessException(CourseErrorCode.OFFERING_NOT_FOUND));
        Professor professor = request.professorId() != null
            ? findProfessor(request.professorId())
            : offering.getProfessor();
        Integer academicYear = orElse(request.academicYear(), offering.getAcademicYear());
        Semester semester = orElse(request.semester(), offering.getSemester());
        String section = orElse(request.section(), offering.getSection());

        if (courseOfferingRepository.existsDuplicate(offeringId, offering.getCourse().getCourseId(),
            professor.getProfessorId(), academicYear, semester, section)) {
            throw new BusinessException(CourseErrorCode.DUPLICATE_COURSE_OFFERING);
        }

        boolean termChanged = !academicYear.equals(offering.getAcademicYear()) || semester != offering.getSemester();
        if (termChanged) {
            offering.changeActive(isCurrentTerm(academicYear, semester.ordinal(), offeringId));
        }
        offering.update(
            professor,
            academicYear,
            semester,
            section,
            orElse(request.grade(), offering.getGrade()),
            orElse(request.credits(), offering.getCredits()),
            request.courseTime() != null ? request.courseTime().strip() : offering.getCourseTime(),
            orElse(request.courseType(), offering.getCourseType()),
            orElse(request.evaluationType(), offering.getEvaluationType()),
            orElse(request.isOnline(), offering.getIsOnline())
        );
        events.publishEvent(new CoursesChanged());
    }

    private CourseOffering saveOffering(Course course, Professor professor, AdminOfferingCreateRequest request) {
        CourseOffering offering = new CourseOffering(
            course,
            professor,
            request.academicYear(),
            request.semester(),
            request.section(),
            request.grade(),
            request.credits(),
            request.courseTime().strip(),
            request.courseType(),
            request.evaluationType(),
            request.isOnline()
        );
        offering.changeActive(isCurrentTerm(request.academicYear(), request.semester().ordinal(), null));
        return courseOfferingRepository.save(offering);
    }

    // CourseOffering.active는 "이번 학기 개설"이라는 뜻이라, 지난 학기 분반을 등록하면 false여야 인기 강의에 섞이지 않는다.
    // 이번 학기는 이미 active인 개설 중 가장 최근 학기로 본다
    private boolean isCurrentTerm(int academicYear, int semesterOrder, Long excludedOfferingId) {
        return !courseOfferingRepository.existsActiveInLaterTerm(academicYear, semesterOrder, excludedOfferingId);
    }

    private Course findCourse(Long courseId) {
        return courseRepository.findById(courseId)
            .orElseThrow(() -> new BusinessException(CourseErrorCode.COURSE_NOT_FOUND));
    }

    private Professor findProfessor(Long professorId) {
        return professorRepository.findById(professorId)
            .orElseThrow(() -> new BusinessException(ProfessorErrorCode.PROFESSOR_NOT_FOUND));
    }

    private static <T> T orElse(T requested, T current) {
        return requested != null ? requested : current;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
