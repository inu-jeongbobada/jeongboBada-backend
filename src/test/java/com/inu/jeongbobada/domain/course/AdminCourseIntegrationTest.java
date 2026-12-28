package com.inu.jeongbobada.domain.course;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.inu.jeongbobada.domain.course.entity.Course;
import com.inu.jeongbobada.domain.course.entity.CourseOffering;
import com.inu.jeongbobada.domain.course.repository.CourseOfferingRepository;
import com.inu.jeongbobada.domain.course.repository.CourseRepository;
import com.inu.jeongbobada.domain.professor.entity.Professor;
import com.inu.jeongbobada.domain.professor.repository.ProfessorRepository;
import com.inu.jeongbobada.domain.user.SignupRequests;
import com.inu.jeongbobada.domain.user.repository.UserRepository;
import com.inu.jeongbobada.global.file.FileStorage;
import com.inu.jeongbobada.global.security.JwtTokenProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// #221: 관리자가 과목과 학기·분반을 등록·수정하고, 과목을 사용자 화면에서 숨긴다
@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class AdminCourseIntegrationTest {

    @MockitoBean
    private FileStorage fileStorage;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private CourseOfferingRepository courseOfferingRepository;

    @Autowired
    private ProfessorRepository professorRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final List<String> studentIds = new ArrayList<>();

    private int suffix;
    private String code;
    private String name;
    private String adminToken;
    private String userToken;
    private Professor professor;
    private Professor otherProfessor;

    @BeforeEach
    void setUp() throws Exception {
        suffix = ThreadLocalRandom.current().nextInt(10_000_000);
        code = "AD" + suffix;
        name = "관리과목" + suffix;
        String adminId = signup("8%08d".formatted(suffix), "ad" + suffix);
        jdbcTemplate.update("update users set role = 'ADMIN' where student_id = ?", adminId);
        adminToken = jwtTokenProvider.createAccessToken(adminId);
        userToken = jwtTokenProvider.createAccessToken(signup("9%08d".formatted(suffix), "us" + suffix));
        professor = professorRepository.save(new Professor(null, "관리김" + suffix, null, null, null, null, null));
        otherProfessor = professorRepository.save(new Professor(null, "관리박" + suffix, null, null, null, null, null));
    }

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("delete from course_review where course_id in (select course_id from course where course_code = ?)", code);
        jdbcTemplate.update("delete from course_offering where course_id in (select course_id from course where course_code = ?)", code);
        jdbcTemplate.update("delete from course where course_code = ?", code);
        professorRepository.deleteAll(List.of(professor, otherProfessor));
        studentIds.forEach(id -> userRepository.findByStudentId(id).ifPresent(userRepository::delete));
    }

    @Test
    void 과목과_분반을_등록하면_사용자_목록에_나온다() throws Exception {
        long courseId = createCourse();
        admin(post("/api/admin/courses/{id}/offerings", courseId), offering(professor, 2026, "SECOND", "002"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.data.section").value("002"));

        mockMvc.perform(get("/api/courses").param("keyword", name))
            .andExpect(jsonPath("$.data.totalElements").value(1))
            .andExpect(jsonPath("$.data.courses[0].courseCode").value(code));
        // 교수명으로도 찾고, 과목 하나에 분반이 모두 들어 있다
        for (String keyword : List.of(name, professor.getProfessorName())) {
            admin(get("/api/admin/courses").param("keyword", keyword), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.items[0].courseId").value(courseId))
                .andExpect(jsonPath("$.data.items[0].hidden").value(false))
                .andExpect(jsonPath("$.data.items[0].offerings[*].section").value(contains("001", "002")));
        }
    }

    @Test
    void 과목은_보낸_값만_바뀌고_빈_소개는_지운다() throws Exception {
        long courseId = createCourse();

        admin(patch("/api/admin/courses/{id}", courseId), "{\"courseName\":\"  " + name + "수정 \"}").andExpect(status().isOk());
        Course renamed = courseRepository.findById(courseId).orElseThrow();
        assertThat(renamed.getCourseName()).isEqualTo(name + "수정");
        assertThat(renamed.getCourseDetail()).isEqualTo("소개");
        assertThat(renamed.isHidden()).isFalse();

        admin(patch("/api/admin/courses/{id}", courseId), "{\"courseDetail\":\"\"}").andExpect(status().isOk());
        assertThat(courseRepository.findById(courseId).orElseThrow().getCourseDetail()).isNull();

        admin(patch("/api/admin/courses/{id}", courseId), "{\"courseName\":\"  \"}")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors[0].field").value("courseName"));
    }

    @Test
    void 분반은_보낸_값만_바뀐다() throws Exception {
        createCourse();
        CourseOffering before = onlyOffering();

        admin(patch("/api/admin/course-offerings/{id}", before.getCourseOfferingId()),
            "{\"professorId\":%d,\"grade\":\"THIRD\",\"courseTime\":\"금 1,2\"}".formatted(otherProfessor.getProfessorId()))
            .andExpect(status().isOk());

        CourseOffering after = onlyOffering();
        assertThat(after.getProfessor().getProfessorId()).isEqualTo(otherProfessor.getProfessorId());
        assertThat(after.getGrade().name()).isEqualTo("THIRD");
        assertThat(after.getCourseTime()).isEqualTo("금 1,2");
        assertThat(after.getSection()).isEqualTo("001");
        assertThat(after.getCredits()).isEqualTo(before.getCredits());
        assertThat(after.getAcademicYear()).isEqualTo(before.getAcademicYear());
    }

    @Test
    void 숨긴_과목은_사용자_화면에서만_빠지고_다시_보이게_할_수_있다() throws Exception {
        long courseId = createCourse();
        writeReviews(courseId, 5);
        assertVisible(courseId, true);

        admin(patch("/api/admin/courses/{id}", courseId), "{\"hidden\":true}").andExpect(status().isOk());
        assertVisible(courseId, false);
        admin(get("/api/admin/courses").param("keyword", name), null)
            .andExpect(jsonPath("$.data.items[0].hidden").value(true));
        assertThat(jdbcTemplate.queryForObject("select count(*) from course_review where course_id = ?", Integer.class, courseId))
            .isEqualTo(5);

        admin(patch("/api/admin/courses/{id}", courseId), "{\"hidden\":false}").andExpect(status().isOk());
        assertVisible(courseId, true);
    }

    // course.active는 이번 학기 개설 여부다. 이 값으로 숨기면 지난 학기에만 열린 과목이 모두 사라진다
    @Test
    void 이번_학기에_열리지_않은_과목은_숨긴_과목이_아니다() throws Exception {
        long courseId = createCourse();
        jdbcTemplate.update("update course set active = false where course_id = ?", courseId);

        mockMvc.perform(get("/api/courses").param("keyword", name)).andExpect(jsonPath("$.data.totalElements").value(1));
        mockMvc.perform(get("/api/courses/{id}", courseId)).andExpect(status().isOk());
    }

    @Test
    void 지난_학기_분반은_이번_학기_개설로_표시하지_않는다() throws Exception {
        long courseId = createCourse();
        admin(post("/api/admin/courses/{id}/offerings", courseId), offering(professor, 2001, "WINTER", "001"))
            .andExpect(status().isCreated());

        List<CourseOffering> offerings = courseOfferingRepository.findAllByCourseIdLatestFirst(courseId);
        assertThat(offerings).extracting(CourseOffering::getAcademicYear).containsExactly(2100, 2001);
        assertThat(offerings).extracting(CourseOffering::isActive).containsExactly(true, false);
    }

    @Test
    void 중복은_409이고_없는_대상은_404다() throws Exception {
        long courseId = createCourse();
        admin(post("/api/admin/courses"), course(code))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE_COURSE_CODE"));
        admin(post("/api/admin/courses/{id}/offerings", courseId), offering(professor, 2100, "WINTER", "001"))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE_COURSE_OFFERING"));

        // 다른 분반을 이미 있는 분반과 같게 바꿀 수 없지만, 자기 자신과 같은 값은 괜찮다
        long firstId = onlyOffering().getCourseOfferingId();
        long secondId = objectMapper.readTree(admin(post("/api/admin/courses/{id}/offerings", courseId),
            offering(professor, 2100, "WINTER", "002")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8))
            .at("/data/courseOfferingId").asLong();
        admin(patch("/api/admin/course-offerings/{id}", secondId), "{\"section\":\"001\"}")
            .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE_COURSE_OFFERING"));
        admin(patch("/api/admin/course-offerings/{id}", firstId), "{\"section\":\"001\"}").andExpect(status().isOk());

        admin(patch("/api/admin/courses/{id}", Long.MAX_VALUE), "{}")
            .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("COURSE_NOT_FOUND"));
        admin(patch("/api/admin/course-offerings/{id}", Long.MAX_VALUE), "{}")
            .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("OFFERING_NOT_FOUND"));
        admin(patch("/api/admin/course-offerings/{id}", firstId), "{\"professorId\":" + Long.MAX_VALUE + "}")
            .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PROFESSOR_NOT_FOUND"));
    }

    @Test
    void 필수값이_없으면_400이고_개설_정보_안의_필드도_알려준다() throws Exception {
        admin(post("/api/admin/courses"), "{\"courseCode\":\"" + code + "\",\"offering\":{\"section\":\"1\"}}")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors[*].field").value(hasItems("courseName", "offering.section", "offering.professorId")));
        assertThat(courseRepository.findByCourseCode(code)).isEmpty();
    }

    @Test
    void 관리자가_아니면_403이고_토큰이_없으면_401이다() throws Exception {
        for (MockHttpServletRequestBuilder request : List.of(
            post("/api/admin/courses").contentType(MediaType.APPLICATION_JSON).content(course(code)),
            get("/api/admin/courses"))) {
            mockMvc.perform(request).andExpect(status().isUnauthorized());
            mockMvc.perform(request.header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }
        assertThat(courseRepository.findByCourseCode(code)).isEmpty();
    }

    private void assertVisible(long courseId, boolean visible) throws Exception {
        mockMvc.perform(get("/api/courses").param("keyword", name))
            .andExpect(jsonPath("$.data.totalElements").value(visible ? 1 : 0));
        mockMvc.perform(get("/api/courses/{id}", courseId)).andExpect(status().is(visible ? 200 : 404));
        mockMvc.perform(get("/api/courses/popular"))
            .andExpect(jsonPath("$.data[?(@.courseId == " + courseId + ")]").value(hasSize(visible ? 1 : 0)));
        int professorId = professor.getProfessorId().intValue();
        mockMvc.perform(get("/api/courses/filters"))
            .andExpect(jsonPath("$.data.professors[*].professorId").value(visible ? hasItem(professorId) : not(hasItem(professorId))));
        mockMvc.perform(get("/api/professors/{id}", professorId))
            .andExpect(jsonPath("$.data.courseList").value(hasSize(visible ? 1 : 0)));
    }

    // 인기 강의는 후기 5개부터 나온다
    private void writeReviews(long courseId, int count) throws Exception {
        for (int i = 0; i < count; i++) {
            String studentId = signup("7%08d".formatted((long) suffix * 10 + i), "r" + i + suffix);
            mockMvc.perform(post("/api/courses/{id}/reviews", courseId)
                    .header("Authorization", "Bearer " + jwtTokenProvider.createAccessToken(studentId))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"professorId":%d,"academicYear":"YEAR_2026","semester":"FIRST","rating":"FIVE",
                         "content":"과제가 많지만 설명이 친절해서 배울 게 많은 수업이었습니다.","groupActivity":"NONE",
                         "attendance":"ELECTRONIC","examCount":"TWO","assignmentFrequency":"NORMAL",
                         "quizFrequency":"LOW","gradingType":"NORMAL"}
                        """.formatted(professor.getProfessorId())))
                .andExpect(status().isOk());
        }
    }

    private long createCourse() throws Exception {
        JsonNode body = objectMapper.readTree(admin(post("/api/admin/courses"), course(code))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        return body.at("/data/courseId").asLong();
    }

    // 다른 테스트나 시간표 데이터보다 항상 최근 학기가 되도록 2100년 겨울학기를 쓴다
    private String course(String courseCode) {
        return "{\"courseCode\":\"%s\",\"courseName\":\"%s\",\"courseDetail\":\"소개\",\"offering\":%s}"
            .formatted(courseCode, name, offering(professor, 2100, "WINTER", "001"));
    }

    private static String offering(Professor professor, int year, String semester, String section) {
        return """
            {"professorId":%d,"academicYear":%d,"semester":"%s","section":"%s","grade":"SECOND","credits":"THIRD",
             "courseTime":"월 1,2","courseType":"MAJOR_CORE"}
            """.formatted(professor.getProfessorId(), year, semester, section);
    }

    private CourseOffering onlyOffering() {
        Course course = courseRepository.findByCourseCode(code).orElseThrow();
        List<CourseOffering> offerings = courseOfferingRepository.findAllByCourseIdLatestFirst(course.getCourseId());
        assertThat(offerings).hasSize(1);
        return offerings.getFirst();
    }

    private ResultActions admin(MockHttpServletRequestBuilder request, String body) throws Exception {
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request.header("Authorization", "Bearer " + adminToken));
    }

    private String signup(String studentId, String nickname) throws Exception {
        studentIds.add(studentId);
        mockMvc.perform(SignupRequests.signup(studentId, "password1", nickname, nickname + "@example.com"))
            .andExpect(status().isCreated());
        SignupRequests.approve(jdbcTemplate, studentId);
        return studentId;
    }
}
