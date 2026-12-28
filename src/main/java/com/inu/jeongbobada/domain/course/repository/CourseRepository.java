package com.inu.jeongbobada.domain.course.repository;

import com.inu.jeongbobada.domain.course.entity.Course;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CourseRepository extends JpaRepository<Course, Long> {

    Optional<Course> findByCourseCode(String courseCode);

    @Query("""
        select c from Course c
        where :keyword = ''
           or replace(c.courseName, ' ', '') like concat('%', :keyword, '%') escape '\\'
           or exists (
               select 1 from CourseOffering o
               where o.course = c
                 and replace(o.professor.professorName, ' ', '') like concat('%', :keyword, '%') escape '\\'
           )
        order by collate(c.courseName as ucs_basic), c.courseId
        """)
    Page<Course> searchForAdmin(@Param("keyword") String keyword, Pageable pageable);
}
