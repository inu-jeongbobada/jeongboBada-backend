package com.inu.jeongbobada.domain.course.repository;

import com.inu.jeongbobada.domain.course.dto.response.CourseFilterOptionsResDto.ProfessorOption;
import com.inu.jeongbobada.domain.course.enums.CourseType;
import com.inu.jeongbobada.domain.course.enums.Credits;
import com.inu.jeongbobada.domain.course.enums.Grade;
import com.inu.jeongbobada.domain.course.entity.CourseOffering;
import com.inu.jeongbobada.domain.course.dto.response.PopularCourseResDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CourseOfferingRepository extends JpaRepository<CourseOffering, Long> {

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

    @Query("""
        select new com.inu.jeongbobada.domain.course.dto.response.CourseFilterOptionsResDto$ProfessorOption(
            p.professorId, p.professorName)
        from Professor p
        where exists (select 1 from CourseOffering o where o.professor = p and o.active = true)
        order by collate(p.professorName as ucs_basic), p.professorId
        """)
    List<ProfessorOption> findActiveProfessors();

    String SEARCH_CONDITIONS = """
            where offering.active = true
              and (:grade is null or offering.grade = :grade)
              and (:category is null or offering.courseType = :category)
              and (:credit is null or offering.credits = :credit)
              and (:professorId is null or professor.professorId = :professorId)
              and (
                (:keyword = '' and :initialPattern = '')
                or (:keyword <> '' and (
                    replace(course.courseName, ' ', '') like concat('%', :keyword, '%') escape '\\'
                    or replace(professor.professorName, ' ', '') like concat('%', :keyword, '%') escape '\\'
                ))
                or (:initialPattern <> '' and (
                    regexp_like(replace(course.courseName, ' ', ''), :initialPattern)
                    or regexp_like(replace(professor.professorName, ' ', ''), :initialPattern)
                ))
              )
            """;

    @Query(
        value = """
            select offering
            from CourseOffering offering
            join fetch offering.course course
            join fetch offering.professor professor
            """ + SEARCH_CONDITIONS + """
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
            """ + SEARCH_CONDITIONS
    )
    Page<CourseOffering> searchActive(
        @Param("keyword") String keyword,
        @Param("initialPattern") String initialPattern,
        @Param("grade") Grade grade,
        @Param("category") CourseType category,
        @Param("credit") Credits credit,
        @Param("professorId") Long professorId,
        @Param("sort") String sort,
        Pageable pageable
    );

    List<CourseOffering> findAllByCourse_CourseIdAndActiveTrue(Long courseId);

    boolean existsByCourse_CourseIdAndProfessor_ProfessorId(Long courseId, Long professorId);

}
