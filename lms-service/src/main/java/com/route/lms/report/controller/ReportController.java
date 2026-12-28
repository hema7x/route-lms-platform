package com.route.lms.report.controller;

import com.route.lms.report.dto.CohortReportQuery;
import com.route.lms.report.dto.CohortReportRow;
import com.route.lms.report.service.ReportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/reports")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @GetMapping("/cohorts")
    public List<CohortReportRow> cohorts(@Valid @ParameterObject CohortReportQuery query) {
        return reportService.cohorts(query.minEnrollments());
    }
}
