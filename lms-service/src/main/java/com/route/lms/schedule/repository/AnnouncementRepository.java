package com.route.lms.schedule.repository;

import com.route.lms.schedule.entity.Announcement;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface AnnouncementRepository extends JpaRepository<Announcement, Long> {

    @EntityGraph(attributePaths = {"author", "cohort.course"})
    List<Announcement> findByCohortIdInOrderByIdDesc(Collection<Long> cohortIds, Limit limit);
}
