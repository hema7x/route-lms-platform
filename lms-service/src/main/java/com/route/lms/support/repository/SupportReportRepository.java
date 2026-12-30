package com.route.lms.support.repository;

import com.route.lms.support.entity.SupportReport;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SupportReportRepository extends JpaRepository<SupportReport, Long> {

    @EntityGraph(attributePaths = {"author", "recipient", "cohort.course", "file"})
    List<SupportReport> findByAuthorIdOrderByIdDesc(Long authorId);

    @EntityGraph(attributePaths = {"author", "recipient", "cohort.course", "file"})
    List<SupportReport> findByRecipientIdOrderByIdDesc(Long recipientId);

    @EntityGraph(attributePaths = {"author", "cohort.course", "file"})
    List<SupportReport> findByRecipientIsNullOrderByIdDesc();
}
