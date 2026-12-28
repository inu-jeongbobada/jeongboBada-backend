package com.inu.jeongbobada.domain.user;

import com.inu.jeongbobada.domain.course.entity.Course;
import com.inu.jeongbobada.domain.course.enums.Semester;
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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// #223: 관리자가 회원을 찾아보고 로그인 잠금을 푼다. 학번·이메일은 가려서 준다
@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class AdminUserIntegrationTest {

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
    private ProfessorRepository professorRepository;

    @Autowired
    private CourseReviewRepository courseReviewRepository;

    @Autowired
    private MaterialRepository materialRepository;

    private final List<User> users = new ArrayList<>();

    private String suffix;
    private String adminToken;
    private User member;

    @BeforeEach
    void setUp() throws Exception {
        suffix = "%06d".formatted(ThreadLocalRandom.current().nextInt(1_000_000));
        User admin = signup("800" + suffix, "admin" + suffix.substring(1));
        jdbcTemplate.update("update users set role = 'ADMIN', verification_status = 'APPROVED' where user_id = ?", admin.getUserId());
        adminToken = jwtTokenProvider.createAccessToken(admin.getStudentId());
        member = signup("900" + suffix, "Me" + suffix);
        SignupRequests.approve(jdbcTemplate, member.getStudentId());
    }

    @AfterEach
    void cleanUp() {
        userRepository.deleteAll(users);
    }

    @Test
    void 학번과_이메일을_가리고_민감한_값은_주지_않는다() throws Exception {
        String maskedStudentId = "900" + suffix.charAt(0) + "***" + suffix.substring(4);

        admin(get("/api/admin/users").param("keyword", member.getNickname()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.totalElements").value(1))
            .andExpect(jsonPath("$.data.items[0].studentId").value(maskedStudentId))
            .andExpect(jsonPath("$.data.items[0].email").value("me***@example.com"));
        admin(get("/api/admin/users/{id}", member.getUserId()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.studentId").value(maskedStudentId))
            .andExpect(jsonPath("$.data.email").value("me***@example.com"))
            .andExpect(jsonPath("$.data.status").value("ACTIVE"))
            .andExpect(jsonPath("$.data.joinedAt").value(notNullValue()))
            .andExpect(jsonPath("$.data.keys()").value(containsInAnyOrder(
                "userId", "nickname", "studentId", "email", "status", "joinedAt", "reviewCount", "materialCount", "lockedUntil")));
    }

    @Test
    void 이메일이_없는_예전_회원도_조회된다() throws Exception {
        jdbcTemplate.update("update users set email = null where user_id = ?", member.getUserId());

        admin(get("/api/admin/users/{id}", member.getUserId()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.email").value(nullValue()));
    }

    // 일부로 찾아지면 한 글자씩 넣어 보며 가린 값을 알아낼 수 있다
    @Test
    void 닉네임은_일부로_찾고_학번과_이메일은_전체가_같을_때만_찾는다() throws Exception {
        for (String found : List.of("me" + suffix, member.getStudentId(), " ME" + suffix + "@example.com ")) {
            admin(get("/api/admin/users").param("keyword", found))
                .andExpect(jsonPath("$.data.items[*].userId").value(contains(member.getUserId().intValue())));
        }
        for (String notFound : List.of(member.getStudentId().substring(0, 8), "me" + suffix + "@example")) {
            admin(get("/api/admin/users").param("keyword", notFound))
                .andExpect(jsonPath("$.data.items[?(@.userId == " + member.getUserId() + ")]").isEmpty());
        }
    }

    @Test
    void 상태로_거르고_최근_가입순으로_페이지를_나눈다() throws Exception {
        User pending = signup("700" + suffix, "Pe" + suffix);
        User rejected = signup("600" + suffix, "Re" + suffix);
        jdbcTemplate.update("update users set verification_status = 'REJECTED' where user_id = ?", rejected.getUserId());
        User locked = signup("500" + suffix, "Lo" + suffix);
        SignupRequests.approve(jdbcTemplate, locked.getStudentId());
        jdbcTemplate.update("update users set login_locked_until = localtimestamp + interval '1 day' where user_id = ?", locked.getUserId());
        // 잠금 시각이 지난 회원은 활성이다
        jdbcTemplate.update("update users set login_locked_until = localtimestamp - interval '1 day' where user_id = ?", member.getUserId());

        for (Map.Entry<String, User> entry : Map.of(
            "PENDING", pending, "REJECTED", rejected, "LOCKED", locked, "ACTIVE", member).entrySet()) {
            admin(get("/api/admin/users").param("keyword", suffix).param("status", entry.getKey()))
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.items[0].userId").value(entry.getValue().getUserId()))
                .andExpect(jsonPath("$.data.items[0].status").value(entry.getKey()))
                .andExpect(jsonPath("$.data.items[0].lockedUntil").value("LOCKED".equals(entry.getKey()) ? notNullValue() : nullValue()));
        }
        admin(get("/api/admin/users").param("keyword", suffix).param("size", "3"))
            .andExpect(jsonPath("$.data.totalElements").value(4))
            .andExpect(jsonPath("$.data.hasNext").value(true))
            .andExpect(jsonPath("$.data.items[*].userId").value(contains(
                locked.getUserId().intValue(), rejected.getUserId().intValue(), pending.getUserId().intValue())));
        admin(get("/api/admin/users").param("status", "UNKNOWN")).andExpect(status().isBadRequest());
    }

    @Test
    void 후기와_학습자료_개수를_준다() throws Exception {
        Professor professor = professorRepository.save(new Professor(null, "회원교수", null, null, null, null, null));
        Course first = courseRepository.save(new Course("회원과목1", "UA" + suffix, null));
        Course second = courseRepository.save(new Course("회원과목2", "UB" + suffix, null));
        List<CourseReview> reviews = courseReviewRepository.saveAll(List.of(review(first, professor), review(second, professor)));
        Material material = materialRepository.save(new Material(first, member, "자료 제목입니다", "설명은 열 글자를 넘게 적었습니다",
            Set.of(MaterialType.SUMMARY), "material/x.pdf", "x.pdf", 1));
        try {
            admin(get("/api/admin/users").param("keyword", member.getNickname()))
                .andExpect(jsonPath("$.data.items[0].reviewCount").value(2))
                .andExpect(jsonPath("$.data.items[0].materialCount").value(1));
        } finally {
            materialRepository.delete(material);
            courseReviewRepository.deleteAll(reviews);
            courseRepository.deleteAll(List.of(first, second));
            professorRepository.delete(professor);
        }
    }

    @Test
    void 잠금을_풀면_바로_로그인되고_실패_횟수도_초기화된다() throws Exception {
        for (int i = 0; i < 4; i++) {
            login("wrong1234").andExpect(status().isUnauthorized());
        }
        login("wrong1234").andExpect(status().isTooManyRequests());
        login("password1").andExpect(status().isTooManyRequests());

        admin(post("/api/admin/users/{id}/unlock", member.getUserId())).andExpect(status().isOk());

        User unlocked = userRepository.findById(member.getUserId()).orElseThrow();
        assertThat(unlocked.getLoginLockedUntil()).isNull();
        assertThat(unlocked.getLoginFailedAttempts()).isZero();
        login("password1").andExpect(status().isOk());
    }

    @Test
    void 없는_회원은_404이고_관리자가_아니면_403_토큰이_없으면_401이다() throws Exception {
        admin(get("/api/admin/users/{id}", Long.MAX_VALUE))
            .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
        admin(post("/api/admin/users/{id}/unlock", Long.MAX_VALUE))
            .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));

        String userToken = jwtTokenProvider.createAccessToken(member.getStudentId());
        for (MockHttpServletRequestBuilder request : List.of(
            get("/api/admin/users"), get("/api/admin/users/{id}", member.getUserId()),
            post("/api/admin/users/{id}/unlock", member.getUserId()))) {
            mockMvc.perform(request).andExpect(status().isUnauthorized());
            mockMvc.perform(request.header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }
    }

    private CourseReview review(Course course, Professor professor) {
        return new CourseReview(member, course, professor, AcademicYear.YEAR_2026, Semester.FIRST, Rating.FOUR,
            "회원의 후기 개수를 확인하는 테스트 후기입니다", GroupActivity.NONE, Attendance.NONE, ExamCount.TWO,
            Frequency.LOW, Frequency.LOW, GradingType.NORMAL);
    }

    private ResultActions login(String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content("{\"studentId\":\"%s\",\"password\":\"%s\"}".formatted(member.getStudentId(), password)));
    }

    private ResultActions admin(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.header("Authorization", "Bearer " + adminToken));
    }

    private User signup(String studentId, String nickname) throws Exception {
        mockMvc.perform(SignupRequests.signup(studentId, "password1", nickname, nickname + "@example.com"))
            .andExpect(status().isCreated());
        User user = userRepository.findByStudentId(studentId).orElseThrow();
        users.add(user);
        return user;
    }
}
