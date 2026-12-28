package com.inu.jeongbobada.domain.courseReview.repository;

import com.inu.jeongbobada.domain.course.enums.Semester;
import com.inu.jeongbobada.domain.courseReview.entity.CourseReview;
import com.inu.jeongbobada.domain.courseReview.enums.AcademicYear;
import com.inu.jeongbobada.domain.courseReview.enums.Rating;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CourseReviewRepository extends JpaRepository<CourseReview, Long> {
    // URL의 과목과 삭제 대상 후기가 실제로 연결돼 있는지 함께 확인한다.
    Optional<CourseReview> findByReviewIdAndCourse_CourseId(Long reviewId, Long courseId);

    // 수강 시기는 후기 정보로만 저장하며, 같은 사용자는 같은 과목·교수 조합에 한 번만 작성할 수 있다.
    boolean existsByUser_UserIdAndCourse_CourseIdAndProfessor_ProfessorId(
        Long userId,
        Long courseId,
        Long professorId
    );

    List<CourseReview> findAllByCourse_CourseIdAndProfessor_ProfessorId(Long courseId, Long professorId);

    // 관리자 목록. 과목·교수를 같이 읽어 N+1을 막는다
    @Query(value = """
        select r from CourseReview r join fetch r.course join fetch r.professor
        where (:keyword = '' or lower(r.content) like lower(concat('%', :keyword, '%')) escape '\\')
          and (:courseId is null or r.course.courseId = :courseId)
          and (:academicYear is null or r.academicYear = :academicYear)
          and (:semester is null or r.semester = :semester)
          and (:rating is null or r.rating = :rating)
        order by r.createdAt desc, r.reviewId desc
        """,
        countQuery = """
        select count(r) from CourseReview r
        where (:keyword = '' or lower(r.content) like lower(concat('%', :keyword, '%')) escape '\\')
          and (:courseId is null or r.course.courseId = :courseId)
          and (:academicYear is null or r.academicYear = :academicYear)
          and (:semester is null or r.semester = :semester)
          and (:rating is null or r.rating = :rating)
        """)
    Page<CourseReview> searchForAdmin(
        @Param("keyword") String keyword,
        @Param("courseId") Long courseId,
        @Param("academicYear") AcademicYear academicYear,
        @Param("semester") Semester semester,
        @Param("rating") Rating rating,
        Pageable pageable
    );

    List<CourseReview> findAllByCourse_CourseIdAndProfessor_ProfessorIdOrderByCreatedAtDescReviewIdDesc(
        Long courseId, Long professorId);

    //  추천 수가 같으면 작성일 후기 ID 내림차순으로 순서를 결정
    List<CourseReview> findAllByCourse_CourseIdAndProfessor_ProfessorIdOrderByLikeCountDescCreatedAtDescReviewIdDesc(
        Long courseId, Long professorId);


    @Query("""
        select r from CourseReview r
        where r.course.courseId = :courseId
          and r.professor.professorId = :professorId
        order by case r.rating
            when com.inu.jeongbobada.domain.courseReview.enums.Rating.FIVE then 5
            when com.inu.jeongbobada.domain.courseReview.enums.Rating.FOUR then 4
            when com.inu.jeongbobada.domain.courseReview.enums.Rating.THREE then 3
            when com.inu.jeongbobada.domain.courseReview.enums.Rating.TWO then 2
            when com.inu.jeongbobada.domain.courseReview.enums.Rating.ONE then 1
            else 0
        end desc, r.createdAt desc, r.reviewId desc
        """)
    List<CourseReview> findByCourseAndProfessorOrderByRating(
        @Param("courseId") Long courseId, @Param("professorId") Long professorId);
}
