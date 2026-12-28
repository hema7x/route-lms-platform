package com.route.lms.report.dao;

import com.route.lms.report.dto.CohortReportRow;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/** Plain JDBC instead of JPA. The value goes in through the ? placeholder, never into the SQL text. */
@Repository
@RequiredArgsConstructor
public class CohortReportDao {

    private static final String SQL = """
            SELECT cohort_id, course_title, cohort_name,
                   SUM(enrolled_count) AS enrolled_count,
                   SUM(passed_count) AS passed_count,
                   MAX(average_final_grade) AS average_final_grade
            FROM cohort_report_view
            GROUP BY cohort_id, course_title, cohort_name
            HAVING SUM(enrolled_count) >= ?
            ORDER BY course_title, cohort_name, cohort_id""";

    private static final RowMapper<CohortReportRow> ROW_MAPPER = (rs, rowNumber) -> new CohortReportRow(
            rs.getLong("cohort_id"),
            rs.getString("course_title"),
            rs.getString("cohort_name"),
            rs.getInt("enrolled_count"),
            rs.getInt("passed_count"),
            rs.getBigDecimal("average_final_grade"));

    private final JdbcTemplate jdbc;

    public List<CohortReportRow> findByMinEnrollments(int minEnrollments) {
        return jdbc.query(SQL, ROW_MAPPER, minEnrollments);
    }
}
