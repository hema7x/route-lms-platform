package com.route.lms.certificate.repository;

import com.route.lms.certificate.entity.Certificate;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CertificateRepository extends JpaRepository<Certificate, Long> {

    boolean existsByVerificationCode(String verificationCode);

    @EntityGraph(attributePaths = {"enrollment.student", "enrollment.cohort.course"})
    Optional<Certificate> findByVerificationCode(String verificationCode);
}
