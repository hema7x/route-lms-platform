package com.route.lms.common.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;

@Slf4j
@RequiredArgsConstructor
class MissingColumns {

    private static final String EXISTS =
            "SELECT COUNT(*) FROM user_tab_columns WHERE table_name = UPPER(?) AND column_name = UPPER(?)";

    private final JdbcTemplate jdbc;

    void add(String table, String column, String definition) {
        Integer found = jdbc.queryForObject(EXISTS, Integer.class, table, column);
        if (found != null && found == 0) {
            jdbc.execute("ALTER TABLE " + table + " ADD (" + column + " " + definition + ")");
            log.info("Added the column {}.{}", table, column);
        }
    }
}
