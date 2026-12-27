package com.inu.jeongbobada.domain.course;

import com.inu.jeongbobada.domain.course.entity.Course;
import com.inu.jeongbobada.domain.course.entity.CourseOffering;
import com.inu.jeongbobada.domain.course.enums.CourseType;
import com.inu.jeongbobada.domain.course.enums.Credits;
import com.inu.jeongbobada.domain.course.enums.EvaluationType;
import com.inu.jeongbobada.domain.course.enums.Grade;
import com.inu.jeongbobada.domain.course.enums.IsOnline;
import com.inu.jeongbobada.domain.course.enums.Semester;
import com.inu.jeongbobada.domain.course.repository.CourseOfferingRepository;
import com.inu.jeongbobada.domain.course.repository.CourseRepository;
import com.inu.jeongbobada.domain.professor.entity.Professor;
import com.inu.jeongbobada.domain.professor.repository.ProfessorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 강의 목록은 분반과 학기를 합쳐 과목+교수당 한 줄이고, 분반별 정보는 상세에서 보여준다.
@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Transactional
class CourseSectionGroupingIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private ProfessorRepository professorRepository;

    @Autowired
    private CourseOfferingRepository courseOfferingRepository;

    private String suffix;
    private Course course;
    private Professor kim;
    private Professor park;

    @BeforeEach
    void setUp() {
        suffix = String.valueOf(ThreadLocalRandom.current().nextInt(100_000_000));
        course = courseRepository.save(new Course("분반묶음" + suffix, "G-" + suffix, null));
        kim = professor("김분반");
        park = professor("박분반");
    }

    @Test
    void 분반과_학기를_합쳐_과목과_교수당_하나만_최근_학기로_보여준다() throws Exception {
        offering(kim, 2025, Semester.SECOND, "001", Credits.SECOND, "월 1").deactivate();
        offering(kim, 2026, Semester.SECOND, "002", Credits.THIRD, "화 2");
        offering(kim, 2026, Semester.SECOND, "001", Credits.THIRD, "수 3");
        offering(park, 2025, Semester.SECOND, "003", Credits.SECOND, "목 4").deactivate();

        for (String keyword : new String[]{"분반묶음" + suffix, "분 반 묶음" + suffix}) {
            mockMvc.perform(get("/api/courses").param("keyword", keyword))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.courses[*].professorName", contains("김분반", "박분반")))
                .andExpect(jsonPath("$.data.courses[*].professorId",
                    contains(kim.getProfessorId().intValue(), park.getProfessorId().intValue())))
                .andExpect(jsonPath("$.data.courses[*].academicYear", contains(2026, 2025)))
                .andExpect(jsonPath("$.data.courses[*].credits", contains("THIRD", "SECOND")))
                .andExpect(jsonPath("$.data.totalElements").value(2));
        }
    }

    @Test
    void 학점_필터와_전체_개수는_과목과_교수별_대표_분반을_기준으로_한다() throws Exception {
        offering(kim, 2025, Semester.SECOND, "001", Credits.SECOND, "월 1").deactivate();
        offering(kim, 2026, Semester.FIRST, "002", Credits.SECOND, "화 2");
        offering(kim, 2026, Semester.FIRST, "001", Credits.THIRD, "수 3");
        offering(park, 2025, Semester.SECOND, "001", Credits.SECOND, "목 4").deactivate();

        mockMvc.perform(get("/api/courses").param("keyword", "분반묶음" + suffix)
                .param("credit", "SECOND").param("size", "1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.courses[*].professorName", contains("박분반")))
            .andExpect(jsonPath("$.data.totalElements").value(1))
            .andExpect(jsonPath("$.data.totalPages").value(1));
    }

    @Test
    void 전체_개수와_페이지_수는_묶은_뒤_기준이다() throws Exception {
        offering(kim, 2026, Semester.SECOND, "001", Credits.THIRD, "월 1");
        offering(kim, 2026, Semester.SECOND, "002", Credits.THIRD, "화 2");
        offering(park, 2026, Semester.SECOND, "003", Credits.THIRD, "수 3");

        mockMvc.perform(get("/api/courses").param("keyword", "분반묶음" + suffix).param("size", "1").param("page", "1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.courses[*].professorName", contains("박분반")))
            .andExpect(jsonPath("$.data.totalElements").value(2))
            .andExpect(jsonPath("$.data.totalPages").value(2))
            .andExpect(jsonPath("$.data.hasNext").value(false));
    }

    @Test
    void 같은_연도에서는_여름학기보다_2학기가_최근이다() throws Exception {
        // 저장된 문자열끼리 비교하면 SUMMER가 SECOND보다 뒤라서 여름학기가 대표로 뽑힌다
        offering(kim, 2026, Semester.SUMMER, "001", Credits.THIRD, "월 1");
        offering(kim, 2026, Semester.SECOND, "001", Credits.THIRD, "화 2");

        mockMvc.perform(get("/api/courses").param("keyword", "분반묶음" + suffix))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.courses[*].semester", contains("SECOND")));
    }

    @Test
    void 상세는_지난_학기까지_분반별로_보여주고_설명은_비어_있을_수_있다() throws Exception {
        offering(kim, 2025, Semester.SECOND, "001", Credits.THIRD, "월 1").deactivate();
        offering(kim, 2026, Semester.SECOND, "002", Credits.THIRD, "화 2");
        offering(kim, 2026, Semester.SECOND, "001", Credits.THIRD, "수 3");

        mockMvc.perform(get("/api/courses/" + course.getCourseId()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.courseDetail").value(nullValue()))
            .andExpect(jsonPath("$.data.offerings[*].academicYear", contains(2026, 2026, 2025)))
            .andExpect(jsonPath("$.data.offerings[*].section", contains("001", "002", "001")))
            .andExpect(jsonPath("$.data.offerings[*].courseTime", contains("수 3", "화 2", "월 1")));
    }

    @Test
    void 성적평가와_수업_방식이_없는_옛_학기도_상세에_나온다() throws Exception {
        courseOfferingRepository.save(new CourseOffering(
            course, kim, 2022, Semester.SECOND, "001", Grade.SECOND, Credits.THIRD,
            "월 1", CourseType.MAJOR_CORE, null, null
        ));

        mockMvc.perform(get("/api/courses/" + course.getCourseId()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.offerings[0].academicYear").value(2022))
            .andExpect(jsonPath("$.data.offerings[0].evaluationType").value(nullValue()))
            .andExpect(jsonPath("$.data.offerings[0].isOnline").value(nullValue()));
    }

    @Test
    void 교수_상세의_강의_목록도_과목당_하나만_보여준다() throws Exception {
        offering(kim, 2025, Semester.SECOND, "001", Credits.THIRD, "월 1").deactivate();
        offering(kim, 2026, Semester.SECOND, "001", Credits.THIRD, "화 2");
        offering(kim, 2026, Semester.SECOND, "002", Credits.THIRD, "수 3");

        mockMvc.perform(get("/api/professors/" + kim.getProfessorId()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.professorDetail").value(nullValue()))
            .andExpect(jsonPath("$.data.courseList[*].courseId", contains(course.getCourseId().intValue())))
            .andExpect(jsonPath("$.data.courseList[*].academicYear", contains(2026)));
    }

    @Test
    void 같은_학기의_같은_분반은_두_번_저장할_수_없다() {
        offering(kim, 2026, Semester.SECOND, "001", Credits.THIRD, "월 1");

        assertThatThrownBy(() -> {
            offering(kim, 2026, Semester.SECOND, "001", Credits.THIRD, "화 2");
            courseOfferingRepository.flush();
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    private Professor professor(String name) {
        return professorRepository.save(new Professor(null, name, null, null, null, null, null));
    }

    private CourseOffering offering(
        Professor professor, int year, Semester semester, String section, Credits credits, String time
    ) {
        return courseOfferingRepository.save(new CourseOffering(
            course, professor, year, semester, section, Grade.SECOND, credits,
            time, CourseType.MAJOR_CORE, EvaluationType.RELATIVE, IsOnline.OFFLINE
        ));
    }
}
