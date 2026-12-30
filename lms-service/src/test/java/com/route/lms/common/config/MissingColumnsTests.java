package com.route.lms.common.config;

import com.route.lms.IntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class MissingColumnsTests {

    @Autowired JdbcTemplate jdbc;

    @AfterEach
    void drop() {
        jdbc.execute("DROP TABLE IF EXISTS zz_upgrade");
    }

    @Test
    void addsAColumnOnceAndKeepsTheRows() {
        jdbc.execute("CREATE TABLE zz_upgrade (id NUMBER)");
        jdbc.update("INSERT INTO zz_upgrade VALUES (1)");
        MissingColumns columns = new MissingColumns(jdbc);
        columns.add("zz_upgrade", "active", "BOOLEAN DEFAULT TRUE NOT NULL");
        columns.add("zz_upgrade", "active", "BOOLEAN DEFAULT TRUE NOT NULL");
        assertThat(jdbc.queryForObject("SELECT active FROM zz_upgrade WHERE id = 1", Boolean.class)).isTrue();
    }
}
