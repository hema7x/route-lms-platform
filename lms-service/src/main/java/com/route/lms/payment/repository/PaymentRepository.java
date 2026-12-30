package com.route.lms.payment.repository;

import com.route.lms.payment.entity.Payment;
import com.route.lms.payment.entity.PaymentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    @EntityGraph(attributePaths = {"student", "cohort.course", "file", "reviewedBy"})
    List<Payment> findByStudentIdOrderByIdDesc(Long studentId);

    @EntityGraph(attributePaths = {"student", "cohort.course", "file", "reviewedBy"})
    List<Payment> findByStatusOrderByIdAsc(PaymentStatus status);

    @EntityGraph(attributePaths = {"student", "cohort.course", "file", "reviewedBy"})
    List<Payment> findTop100ByStatusNotOrderByReviewedAtDescIdDesc(PaymentStatus status);

    Optional<Payment> findFirstByStudentIdAndCohortIdOrderByIdDesc(Long studentId, Long cohortId);

    boolean existsByStudentIdAndCohortIdAndStatus(Long studentId, Long cohortId, PaymentStatus status);

    long countByCohortIdAndStatus(Long cohortId, PaymentStatus status);

    long countByStatus(PaymentStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Payment> findForUpdateById(Long id);
}
