package com.route.lms.course.repository;

import com.route.lms.course.entity.Course;
import com.route.lms.course.entity.CourseStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface CourseRepository extends JpaRepository<Course, Long>, JpaSpecificationExecutor<Course> {

    /** One query for everything the details page shows. */
    @EntityGraph(attributePaths = {"instructor", "tags", "lessons"})
    Optional<Course> findWithDetailsById(Long id);

    /** Loads the instructors with the page, instead of one more query per instructor. */
    @Override
    @EntityGraph(attributePaths = "instructor")
    Page<Course> findAll(Specification<Course> specification, Pageable pageable);

    boolean existsByIdAndStatusNot(Long id, CourseStatus status);
}
