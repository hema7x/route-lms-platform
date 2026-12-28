package com.route.lms.cohort.repository;

import com.route.lms.cohort.entity.Cohort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CohortRepository extends JpaRepository<Cohort, Long> {

    @EntityGraph(attributePaths = "course")
    Optional<Cohort> findWithCourseById(Long id);
}
