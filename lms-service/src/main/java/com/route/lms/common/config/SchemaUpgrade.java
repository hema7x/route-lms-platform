package com.route.lms.common.config;

import org.springframework.boot.jpa.autoconfigure.EntityManagerFactoryDependsOnPostProcessor;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
public class SchemaUpgrade {

    @Bean
    static EntityManagerFactoryDependsOnPostProcessor entitiesWaitForColumns() {
        return new EntityManagerFactoryDependsOnPostProcessor("missingColumns");
    }

    @Bean
    @DependsOnDatabaseInitialization
    MissingColumns missingColumns(JdbcTemplate jdbc) {
        MissingColumns columns = new MissingColumns(jdbc);
        columns.add("users", "status", "VARCHAR2(20 CHAR) DEFAULT 'ACTIVE' NOT NULL");
        columns.add("users", "bio", "VARCHAR2(300 CHAR)");
        columns.add("users", "photo_key", "VARCHAR2(36 CHAR)");
        columns.add("users", "email_grades", "BOOLEAN DEFAULT TRUE NOT NULL");
        columns.add("users", "email_news", "BOOLEAN DEFAULT TRUE NOT NULL");
        columns.add("users", "email_posts", "BOOLEAN DEFAULT TRUE NOT NULL");
        columns.add("users", "email_due", "BOOLEAN DEFAULT TRUE NOT NULL");
        columns.add("courses", "cover", "VARCHAR2(20 CHAR)");
        columns.add("courses", "learn", "VARCHAR2(2000 CHAR)");
        columns.add("courses", "price", "NUMBER(8,2) DEFAULT 0 NOT NULL");
        columns.add("courses", "about", "CLOB");
        columns.add("courses", "audience", "VARCHAR2(2000 CHAR)");
        columns.add("courses", "requirements", "VARCHAR2(2000 CHAR)");
        columns.add("lessons", "video_file_id",
                "NUMBER(19) CONSTRAINT fk_lessons_video REFERENCES stored_files (id)");
        columns.add("lessons", "youtube_id", "VARCHAR2(11 CHAR)");
        columns.add("lessons", "drive_id", "VARCHAR2(100 CHAR)");
        columns.add("cohorts", "meets", "VARCHAR2(150 CHAR)");
        columns.add("enrollments", "access_active", "BOOLEAN DEFAULT TRUE NOT NULL");
        columns.add("assignments", "file_id",
                "NUMBER(19) CONSTRAINT fk_assignments_file REFERENCES stored_files (id)");
        columns.add("submissions", "file_id",
                "NUMBER(19) CONSTRAINT fk_submissions_file REFERENCES stored_files (id)");
        return columns;
    }
}
