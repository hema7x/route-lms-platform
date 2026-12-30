package com.route.lms.certificate.service;

import com.route.lms.certificate.dto.CertificateResponse;
import com.route.lms.certificate.dto.MyCertificateResponse;
import com.route.lms.certificate.repository.CertificateRepository;
import com.route.lms.common.error.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CertificateService {

    private final CertificateRepository certificates;

    @Transactional(readOnly = true)
    public CertificateResponse verify(String code) {
        return certificates.findByVerificationCode(code).map(CertificateResponse::from)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CERTIFICATE_NOT_FOUND",
                        "No certificate has this code"));
    }

    @Transactional(readOnly = true)
    public List<MyCertificateResponse> mine(Long studentId) {
        return certificates.findByEnrollmentStudentIdOrderByIdDesc(studentId).stream()
                .map(MyCertificateResponse::from).toList();
    }
}
