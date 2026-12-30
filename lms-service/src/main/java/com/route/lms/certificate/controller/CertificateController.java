package com.route.lms.certificate.controller;

import com.route.lms.certificate.dto.CertificateResponse;
import com.route.lms.certificate.dto.CloseCohortResponse;
import com.route.lms.certificate.dto.MyCertificateResponse;
import com.route.lms.certificate.service.CertificateService;
import com.route.lms.certificate.service.CohortClosingService;
import com.route.lms.common.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class CertificateController {

    private final CohortClosingService closingService;
    private final CertificateService certificateService;

    @PostMapping("/admin/cohorts/{id}/close")
    @PreAuthorize("hasRole('ADMIN')")
    public CloseCohortResponse close(@PathVariable Long id) {
        return closingService.close(id);
    }

    @GetMapping("/certificates/verify/{code}")
    @SecurityRequirements
    public CertificateResponse verify(@PathVariable String code) {
        return certificateService.verify(code);
    }

    @GetMapping("/certificates/mine")
    @PreAuthorize("hasRole('STUDENT')")
    public List<MyCertificateResponse> mine(@AuthenticationPrincipal AuthenticatedUser user) {
        return certificateService.mine(user.id());
    }
}
