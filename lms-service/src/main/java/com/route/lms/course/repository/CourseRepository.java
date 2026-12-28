package com.route.lms.course.repository;

import com.route.lms.course.entity.Course;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface CourseRepository extends JpaRepository<Course, Long>, JpaSpecificationExecutor<Course> {

    /** Loads the instructors with the page, instead of one more query per instructor. */
    @Override
    @EntityGraph(attributePaths = "instructor")
    Page<Course> findAll(Specification<Course> specification, Pageable pageable);
}
