package com.route.lms.course.repository;

import com.route.lms.course.entity.Course;
import com.route.lms.course.entity.CourseStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface CourseRepository extends JpaRepository<Course, Long>, JpaSpecificationExecutor<Course> {

    @EntityGraph(attributePaths = {"instructor", "tags", "lessons"})
    Optional<Course> findWithDetailsById(Long id);

    @Override
    @EntityGraph(attributePaths = "instructor")
    Page<Course> findAll(Specification<Course> specification, Pageable pageable);

    boolean existsByIdAndStatusNot(Long id, CourseStatus status);

    List<Course> findByPrerequisiteIdAndStatus(Long prerequisiteId, CourseStatus status);

    @EntityGraph(attributePaths = "instructor")
    List<Course> findByInstructorIdOrderByIdDesc(Long instructorId);

    @EntityGraph(attributePaths = "instructor")
    List<Course> findAllByOrderByIdDesc();
}
