package com.route.lms.schedule.repository;

import com.route.lms.schedule.entity.LiveClass;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface LiveClassRepository extends JpaRepository<LiveClass, Long> {

    @EntityGraph(attributePaths = "cohort.course")
    List<LiveClass> findByCohortIdInOrderByStartsAtAsc(Collection<Long> cohortIds);
}
