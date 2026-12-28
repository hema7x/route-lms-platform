package com.route.lms.report.service;

import com.route.lms.report.dao.CohortReportDao;
import com.route.lms.report.dto.CohortReportRow;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final CohortReportDao cohortReportDao;

    @Transactional(readOnly = true)
    public List<CohortReportRow> cohorts(int minEnrollments) {
        return cohortReportDao.findByMinEnrollments(minEnrollments);
    }
}
