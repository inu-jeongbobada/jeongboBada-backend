package com.inu.jeongbobada.domain.course.repository;

import com.inu.jeongbobada.domain.course.entity.CourseOffering;
import com.inu.jeongbobada.domain.course.dto.response.PopularCourseResDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CourseOfferingRepository extends JpaRepository<CourseOffering, Long> {

    // 과목+교수마다 대표 한 행만 남기는 조건: 가장 최근 학기의 첫 분반.
    // Semester는 문자열로 저장돼서 그대로 비교하면 가나다순(FIRST < SECOND < SUMMER)이 되므로 순서를 숫자로 바꿔 비교한다
    String IS_REPRESENTATIVE = """
         not exists (
            select 1 from CourseOffering other
            where other.course = offering.course
              and other.professor = offering.professor
              and (
                other.academicYear > offering.academicYear
                or (other.academicYear = offering.academicYear and
                    case other.semester when FIRST then 1 when SUMMER then 2 when SECOND then 3 when WINTER then 4 end
                    > case offering.semester when FIRST then 1 when SUMMER then 2 when SECOND then 3 when WINTER then 4 end)
                or (other.academicYear = offering.academicYear
                    and other.semester = offering.semester
                    and other.section < offering.section)
              )
         )
        """;

    @Query("""
        select new com.inu.jeongbobada.domain.course.dto.response.PopularCourseResDto(
            c.courseId, p.professorId, c.courseName, o.credits, o.courseType,
            avg(case r.rating when ONE then 1 when TWO then 2 when THREE then 3
                     when FOUR then 4 when FIVE then 5 end))
        from CourseOffering o join o.course c join o.professor p
        join CourseReview r on r.course = c and r.professor = p
        where o.active = true and o.courseOfferingId = (
            select min(a.courseOfferingId) from CourseOffering a
            where a.active = true and a.course = c and a.professor = p)
        group by c.courseId, p.professorId, c.courseName, o.credits, o.courseType
        having count(r) >= 5
        order by avg(case r.rating when ONE then 1 when TWO then 2 when THREE then 3
                     when FOUR then 4 when FIVE then 5 end) desc,
                 count(r) desc, collate(c.courseName as ucs_basic), c.courseId, p.professorId
        """)
    List<PopularCourseResDto> findPopularCourses(Pageable pageable);

    @Query(
        value = """
            select offering
            from CourseOffering offering
            join fetch offering.course course
            join fetch offering.professor professor
            where """ + IS_REPRESENTATIVE + """
            order by case when :sort = 'rating' then (
                         select coalesce(avg(case review.rating
                             when com.inu.jeongbobada.domain.courseReview.enums.Rating.ONE then 1.0
                             when com.inu.jeongbobada.domain.courseReview.enums.Rating.TWO then 2.0
                             when com.inu.jeongbobada.domain.courseReview.enums.Rating.THREE then 3.0
                             when com.inu.jeongbobada.domain.courseReview.enums.Rating.FOUR then 4.0
                             when com.inu.jeongbobada.domain.courseReview.enums.Rating.FIVE then 5.0
                         end), 0.0)
                         from CourseReview review
                         where review.course = course
                           and review.professor = professor
                     ) end desc,
                     collate(course.courseName as ucs_basic) asc,
                     collate(professor.professorName as ucs_basic) asc,
                     offering.courseOfferingId asc
            """,
        countQuery = """
            select count(offering)
            from CourseOffering offering
            where """ + IS_REPRESENTATIVE + """
            """
    )
    Page<CourseOffering> findAllRepresentative(
        @Param("sort") String sort,
        Pageable pageable
    );

    @Query(
        value = """
            select offering
            from CourseOffering offering
            join fetch offering.course course
            join fetch offering.professor professor
            where """ + IS_REPRESENTATIVE + """
              and (
                replace(course.courseName, ' ', '') like concat('%', :keyword, '%') escape '\\'
                or replace(professor.professorName, ' ', '') like concat('%', :keyword, '%') escape '\\'
              )
            order by case when :sort = 'rating' then (
                         select coalesce(avg(case review.rating
                             when com.inu.jeongbobada.domain.courseReview.enums.Rating.ONE then 1.0
                             when com.inu.jeongbobada.domain.courseReview.enums.Rating.TWO then 2.0
                             when com.inu.jeongbobada.domain.courseReview.enums.Rating.THREE then 3.0
                             when com.inu.jeongbobada.domain.courseReview.enums.Rating.FOUR then 4.0
                             when com.inu.jeongbobada.domain.courseReview.enums.Rating.FIVE then 5.0
                         end), 0.0)
                         from CourseReview review
                         where review.course = course
                           and review.professor = professor
                     ) end desc,
                     collate(course.courseName as ucs_basic) asc,
                     collate(professor.professorName as ucs_basic) asc,
                     offering.courseOfferingId asc
            """,
        countQuery = """
            select count(offering)
            from CourseOffering offering
            join offering.course course
            join offering.professor professor
            where """ + IS_REPRESENTATIVE + """
              and (
                replace(course.courseName, ' ', '') like concat('%', :keyword, '%') escape '\\'
                or replace(professor.professorName, ' ', '') like concat('%', :keyword, '%') escape '\\'
              )
            """
    )
    Page<CourseOffering> searchRepresentativeByKeyword(
        @Param("keyword") String keyword,
        @Param("sort") String sort,
        Pageable pageable
    );

    @Query(
        value = """
            select offering
            from CourseOffering offering
            join fetch offering.course course
            join fetch offering.professor professor
            where """ + IS_REPRESENTATIVE + """
              and (
                regexp_like(replace(course.courseName, ' ', ''), :initialPattern)
                or regexp_like(replace(professor.professorName, ' ', ''), :initialPattern)
              )
            order by case when :sort = 'rating' then (
                         select coalesce(avg(case review.rating
                             when com.inu.jeongbobada.domain.courseReview.enums.Rating.ONE then 1.0
                             when com.inu.jeongbobada.domain.courseReview.enums.Rating.TWO then 2.0
                             when com.inu.jeongbobada.domain.courseReview.enums.Rating.THREE then 3.0
                             when com.inu.jeongbobada.domain.courseReview.enums.Rating.FOUR then 4.0
                             when com.inu.jeongbobada.domain.courseReview.enums.Rating.FIVE then 5.0
                         end), 0.0)
                         from CourseReview review
                         where review.course = course
                           and review.professor = professor
                     ) end desc,
                     collate(course.courseName as ucs_basic) asc,
                     collate(professor.professorName as ucs_basic) asc,
                     offering.courseOfferingId asc
            """,
        countQuery = """
            select count(offering)
            from CourseOffering offering
            join offering.course course
            join offering.professor professor
            where """ + IS_REPRESENTATIVE + """
              and (
                regexp_like(replace(course.courseName, ' ', ''), :initialPattern)
                or regexp_like(replace(professor.professorName, ' ', ''), :initialPattern)
              )
            """
    )
    Page<CourseOffering> searchRepresentativeByInitialConsonant(
        @Param("initialPattern") String initialPattern,
        @Param("sort") String sort,
        Pageable pageable
    );

    @Query("""
        select offering
        from CourseOffering offering
        join fetch offering.professor professor
        where offering.course.courseId = :courseId
        order by offering.academicYear desc,
                 case offering.semester when FIRST then 1 when SUMMER then 2 when SECOND then 3 when WINTER then 4 end desc,
                 collate(professor.professorName as ucs_basic) asc,
                 professor.professorId asc,
                 offering.section asc
        """)
    List<CourseOffering> findAllByCourseIdLatestFirst(@Param("courseId") Long courseId);

    @Query("""
        select offering
        from CourseOffering offering
        join fetch offering.course course
        join fetch offering.professor professor
        where professor.professorId = :professorId and """ + IS_REPRESENTATIVE + """
        order by collate(course.courseName as ucs_basic) asc,
                 course.courseId asc
        """)
    List<CourseOffering> findRepresentativeByProfessorId(@Param("professorId") Long professorId);

    boolean existsByCourse_CourseIdAndProfessor_ProfessorId(Long courseId, Long professorId);

}
