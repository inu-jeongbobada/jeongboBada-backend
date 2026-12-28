package com.inu.jeongbobada.domain.courseReview;

import com.inu.jeongbobada.domain.course.entity.Course;
import com.inu.jeongbobada.domain.course.entity.CourseOffering;
import com.inu.jeongbobada.domain.course.enums.CourseType;
import com.inu.jeongbobada.domain.course.enums.Credits;
import com.inu.jeongbobada.domain.course.enums.Grade;
import com.inu.jeongbobada.domain.course.enums.Semester;
import com.inu.jeongbobada.domain.course.repository.CourseOfferingRepository;
import com.inu.jeongbobada.domain.course.repository.CourseRepository;
import com.inu.jeongbobada.domain.courseReview.entity.CourseReview;
import com.inu.jeongbobada.domain.courseReview.enums.AcademicYear;
import com.inu.jeongbobada.domain.courseReview.enums.Attendance;
import com.inu.jeongbobada.domain.courseReview.enums.ExamCount;
import com.inu.jeongbobada.domain.courseReview.enums.Frequency;
import com.inu.jeongbobada.domain.courseReview.enums.GradingType;
import com.inu.jeongbobada.domain.courseReview.enums.GroupActivity;
import com.inu.jeongbobada.domain.courseReview.enums.Rating;
import com.inu.jeongbobada.domain.courseReview.repository.CourseReviewRepository;
import com.inu.jeongbobada.domain.material.entity.Material;
import com.inu.jeongbobada.domain.material.enums.MaterialType;
import com.inu.jeongbobada.domain.material.repository.MaterialRepository;
import com.inu.jeongbobada.domain.professor.entity.Professor;
import com.inu.jeongbobada.domain.professor.repository.ProfessorRepository;
import com.inu.jeongbobada.domain.user.SignupRequests;
import com.inu.jeongbobada.domain.user.entity.User;
import com.inu.jeongbobada.domain.user.repository.UserRepository;
import com.inu.jeongbobada.global.file.FileStorage;
import com.inu.jeongbobada.global.security.JwtTokenProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// #222: 관리자가 전체 후기·학습자료를 찾아보고 다른 사용자의 글을 삭제한다
@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class AdminContentIntegrationTest {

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

    @Autowired
    private CourseReviewRepository courseReviewRepository;

    @Autowired
    private MaterialRepository materialRepository;

    private final List<User> users = new ArrayList<>();

    private int suffix;
    private String adminToken;
    private String userToken;
    private User writer;
    private User other;
    private Professor professor;
    private Course course;
    private Course otherCourse;

    @BeforeEach
    void setUp() throws Exception {
        suffix = ThreadLocalRandom.current().nextInt(1_000_000);
        User admin = signup("8%08d".formatted(suffix), "ad" + suffix);
        jdbcTemplate.update("update users set role = 'ADMIN' where user_id = ?", admin.getUserId());
        adminToken = jwtTokenProvider.createAccessToken(admin.getStudentId());
        writer = signup("9%08d".formatted(suffix), "wr" + suffix);
        other = signup("7%08d".formatted(suffix), "ot" + suffix);
        userToken = jwtTokenProvider.createAccessToken(other.getStudentId());
        professor = professorRepository.save(new Professor(null, "관리교수" + suffix, null, null, null, null, null));
        course = courseRepository.save(new Course("관리과목" + suffix, "RA" + suffix, null));
        otherCourse = courseRepository.save(new Course("다른과목" + suffix, "RB" + suffix, null));
    }

    @AfterEach
    void cleanUp() {
        for (Course c : List.of(course, otherCourse)) {
            jdbcTemplate.update("delete from course_review where course_id = ?", c.getCourseId());
            jdbcTemplate.update("delete from course_material_type where material_id in (select material_id from course_material where course_id = ?)", c.getCourseId());
            jdbcTemplate.update("delete from course_material where course_id = ?", c.getCourseId());
            jdbcTemplate.update("delete from course_offering where course_id = ?", c.getCourseId());
            courseRepository.delete(c);
        }
        professorRepository.delete(professor);
        userRepository.deleteAll(users);
    }

    @Test
    void 후기를_조건으로_찾고_작성자_정보는_주지_않는다() throws Exception {
        long older = review(writer, course, Rating.ONE, Semester.FIRST, "100% 과제만 하는 수업 Alpha" + suffix);
        long newer = review(other, course, Rating.FIVE, Semester.SECOND, "설명이 친절한 수업이었습니다 beta" + suffix);
        review(writer, otherCourse, Rating.ONE, Semester.FIRST, "다른 과목의 후기입니다 정말로요 alpha" + suffix);
        String courseId = course.getCourseId().toString();

        admin(get("/api/admin/reviews").param("courseId", courseId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.totalElements").value(2))
            .andExpect(jsonPath("$.data.items[*].reviewId").value(contains((int) newer, (int) older)))
            .andExpect(jsonPath("$.data.items[0].professorName").value(professor.getProfessorName()))
            .andExpect(jsonPath("$.data.items[0].keys()").value(containsInAnyOrder(
                "reviewId", "courseId", "courseName", "professorId", "professorName",
                "academicYear", "semester", "rating", "content", "createdAt", "updatedAt")));

        for (String[] filter : List.of(
            new String[]{"keyword", "ALPHA" + suffix}, new String[]{"keyword", "100%"},
            new String[]{"rating", "ONE"}, new String[]{"semester", "FIRST"})) {
            admin(get("/api/admin/reviews").param("courseId", courseId).param(filter[0], filter[1]))
                .andExpect(jsonPath("$.data.items[*].reviewId").value(contains((int) older)));
        }
        admin(get("/api/admin/reviews").param("courseId", courseId).param("academicYear", "YEAR_2023"))
            .andExpect(jsonPath("$.data.totalElements").value(0));
        admin(get("/api/admin/reviews").param("courseId", courseId).param("size", "1").param("page", "1"))
            .andExpect(jsonPath("$.data.items[*].reviewId").value(contains((int) older)))
            .andExpect(jsonPath("$.data.totalPages").value(2))
            .andExpect(jsonPath("$.data.hasNext").value(false));
    }

    @Test
    void 다른_사람의_후기를_삭제하고_인기_강의에도_바로_반영된다() throws Exception {
        courseOfferingRepository.save(new CourseOffering(course, professor, 2026, Semester.SECOND, "001",
            Grade.SECOND, Credits.THIRD, "월 1", CourseType.MAJOR_CORE, null, null));
        for (int i = 0; i < 4; i++) {
            review(signup("6%08d".formatted(suffix * 10 + i), "p" + i + suffix), course, Rating.FIVE, Semester.FIRST, "인기 강의 확인용 후기 내용입니다 " + i);
        }
        long reviewId = review(writer, course, Rating.FIVE, Semester.FIRST, "인기 강의 확인용 후기 내용입니다 마지막");
        // 캐시를 비우고 5개로 채운 상태를 만든다
        long throwaway = review(writer, otherCourse, Rating.ONE, Semester.FIRST, "캐시를 비우려고 지우는 후기 내용입니다");
        admin(delete("/api/admin/reviews/{id}", throwaway)).andExpect(status().isOk());
        String card = "$.data[?(@.courseId == " + course.getCourseId() + ")]";
        mockMvc.perform(get("/api/courses/popular")).andExpect(jsonPath(card).value(hasSize(1)));

        admin(delete("/api/admin/reviews/{id}", reviewId)).andExpect(status().isOk());

        assertThat(courseReviewRepository.existsById(reviewId)).isFalse();
        mockMvc.perform(get("/api/courses/popular")).andExpect(jsonPath(card).value(hasSize(0)));
        admin(delete("/api/admin/reviews/{id}", reviewId))
            .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("COURSE_REVIEW_NOT_FOUND"));
    }

    @Test
    void 학습자료를_조건으로_찾는다() throws Exception {
        long older = material(writer, course, "중간고사 정리 Alpha", Set.of(MaterialType.SUMMARY, MaterialType.PROBLEM_SOLVING));
        long newer = material(other, course, "기말고사 풀이", Set.of(MaterialType.PROBLEM_SOLVING));
        String courseId = course.getCourseId().toString();

        admin(get("/api/admin/materials").param("courseId", courseId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.items[*].materialId").value(contains((int) newer, (int) older)))
            .andExpect(jsonPath("$.data.items[1].nickname").value(writer.getNickname()))
            .andExpect(jsonPath("$.data.items[1].fileName").value("원본.pdf"))
            .andExpect(jsonPath("$.data.items[1].materialTypes").value(containsInAnyOrder("SUMMARY", "PROBLEM_SOLVING")));

        for (String[] filter : List.of(
            new String[]{"keyword", "alpha"}, new String[]{"keyword", writer.getNickname()}, new String[]{"materialType", "SUMMARY"})) {
            admin(get("/api/admin/materials").param("courseId", courseId).param(filter[0], filter[1]))
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.items[*].materialId").value(contains((int) older)));
        }
    }

    @Test
    void 다른_사람의_학습자료와_파일을_삭제한다() throws Exception {
        long materialId = material(writer, course, "삭제할 자료입니다", Set.of(MaterialType.SUMMARY));

        // 일반 삭제 API는 그대로 본인 글만 지운다
        mockMvc.perform(delete("/api/materials/{id}", materialId).header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("MATERIAL_NOT_OWNER"));
        verify(fileStorage, never()).delete(anyString());

        admin(delete("/api/admin/materials/{id}", materialId)).andExpect(status().isOk());

        assertThat(materialRepository.existsById(materialId)).isFalse();
        verify(fileStorage).delete("material/" + suffix + ".pdf");
        admin(delete("/api/admin/materials/{id}", materialId))
            .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("MATERIAL_NOT_FOUND"));
    }

    @Test
    void 관리자가_아니면_403이고_토큰이_없으면_401이다() throws Exception {
        long reviewId = review(writer, course, Rating.ONE, Semester.FIRST, "일반 사용자가 지울 수 없는 후기 내용입니다");
        long materialId = material(writer, course, "지울 수 없는 자료", Set.of(MaterialType.SUMMARY));

        for (String path : List.of("/api/admin/reviews", "/api/admin/materials")) {
            mockMvc.perform(get(path)).andExpect(status().isUnauthorized());
            mockMvc.perform(get(path).header("Authorization", "Bearer " + userToken)).andExpect(status().isForbidden());
        }
        for (String path : List.of("/api/admin/reviews/" + reviewId, "/api/admin/materials/" + materialId)) {
            mockMvc.perform(delete(path)).andExpect(status().isUnauthorized());
            mockMvc.perform(delete(path).header("Authorization", "Bearer " + userToken)).andExpect(status().isForbidden());
        }
        assertThat(courseReviewRepository.existsById(reviewId)).isTrue();
        assertThat(materialRepository.existsById(materialId)).isTrue();
    }

    private ResultActions admin(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.header("Authorization", "Bearer " + adminToken));
    }

    private long review(User user, Course target, Rating rating, Semester semester, String content) {
        return courseReviewRepository.save(new CourseReview(user, target, professor, AcademicYear.YEAR_2026, semester, rating,
            content, GroupActivity.NONE, Attendance.NONE, ExamCount.TWO, Frequency.LOW, Frequency.LOW, GradingType.NORMAL)).getReviewId();
    }

    private long material(User user, Course target, String title, Set<MaterialType> types) {
        return materialRepository.save(new Material(target, user, title, "설명은 열 글자를 넘게 적었습니다", types,
            "material/" + suffix + ".pdf", "원본.pdf", 10)).getMaterialId();
    }

    private User signup(String studentId, String nickname) throws Exception {
        mockMvc.perform(SignupRequests.signup(studentId, "password1", nickname, nickname + "@example.com"))
            .andExpect(status().isCreated());
        SignupRequests.approve(jdbcTemplate, studentId);
        User user = userRepository.findByStudentId(studentId).orElseThrow();
        users.add(user);
        return user;
    }
}
