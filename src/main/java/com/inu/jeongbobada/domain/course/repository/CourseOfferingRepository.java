package com.inu.jeongbobada.domain.course.repository;

import com.inu.jeongbobada.domain.course.dto.response.CourseFilterOptionsResDto.ProfessorOption;
import com.inu.jeongbobada.domain.course.enums.CourseType;
import com.inu.jeongbobada.domain.course.enums.Credits;
import com.inu.jeongbobada.domain.course.enums.Grade;
import com.inu.jeongbobada.domain.course.enums.Semester;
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
        where o.active = true and c.hidden = false and o.courseOfferingId = (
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
        where exists (select 1 from CourseOffering o where o.professor = p and o.course.hidden = false)
        order by collate(p.professorName as ucs_basic), p.professorId
        """)
    List<ProfessorOption> findOfferingProfessors();

    String SEARCH_CONDITIONS = """
            where """ + IS_REPRESENTATIVE + """
              and course.hidden = false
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
    Page<CourseOffering> searchRepresentative(
        @Param("keyword") String keyword,
        @Param("initialPattern") String initialPattern,
        @Param("grade") Grade grade,
        @Param("category") CourseType category,
        @Param("credit") Credits credit,
        @Param("professorId") Long professorId,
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
        where professor.professorId = :professorId and course.hidden = false and """ + IS_REPRESENTATIVE + """
        order by collate(course.courseName as ucs_basic) asc,
                 course.courseId asc
        """)
    List<CourseOffering> findRepresentativeByProfessorId(@Param("professorId") Long professorId);

    @Query("""
        select offering
        from CourseOffering offering
        join fetch offering.professor professor
        where offering.course.courseId in :courseIds
        order by offering.academicYear desc,
                 case offering.semester when FIRST then 1 when SUMMER then 2 when SECOND then 3 when WINTER then 4 end desc,
                 collate(professor.professorName as ucs_basic) asc,
                 professor.professorId asc,
                 offering.section asc
        """)
    List<CourseOffering> findAllByCourseIdsLatestFirst(@Param("courseIds") List<Long> courseIds);

    boolean existsByCourse_CourseIdAndProfessor_ProfessorId(Long courseId, Long professorId);

    boolean existsByCourse_CourseIdAndProfessor_ProfessorIdAndAcademicYearAndSemesterAndSection(
        Long courseId, Long professorId, Integer academicYear, Semester semester, String section);

    // 수정하려는 개설 자신은 빼고 본다
    @Query("""
        select count(o) > 0 from CourseOffering o
        where o.courseOfferingId <> :offeringId
          and o.course.courseId = :courseId
          and o.professor.professorId = :professorId
          and o.academicYear = :academicYear
          and o.semester = :semester
          and o.section = :section
        """)
    boolean existsDuplicate(
        @Param("offeringId") Long offeringId,
        @Param("courseId") Long courseId,
        @Param("professorId") Long professorId,
        @Param("academicYear") Integer academicYear,
        @Param("semester") Semester semester,
        @Param("section") String section
    );

    // semesterOrder는 Semester.ordinal() (FIRST 0, SUMMER 1, SECOND 2, WINTER 3)
    @Query("""
        select count(o) > 0 from CourseOffering o
        where o.active = true
          and (:excludedOfferingId is null or o.courseOfferingId <> :excludedOfferingId)
          and (
            o.academicYear > :academicYear
            or (o.academicYear = :academicYear and
                case o.semester when FIRST then 0 when SUMMER then 1 when SECOND then 2 when WINTER then 3 end > :semesterOrder)
          )
        """)
    boolean existsActiveInLaterTerm(
        @Param("academicYear") int academicYear,
        @Param("semesterOrder") int semesterOrder,
        @Param("excludedOfferingId") Long excludedOfferingId
    );

}
