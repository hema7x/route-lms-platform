package com.route.lms;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.oracle.OracleContainer;
import org.testcontainers.utility.DockerImageName;

/** The same images as docker-compose.yml. Static, so all application contexts of one test run share them. */
@TestConfiguration(proxyBeanMethods = false)
class TestContainers {

    private static final OracleContainer ORACLE =
            new OracleContainer(DockerImageName.parse("gvenzl/oracle-free:23.26.4-slim-faststart"))
                    .withUsername("ROUTE_LMS").withPassword("tests_only_1");
    private static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse("redis:8.6-alpine")).withExposedPorts(6379);

    /** Not closed with the context, because another context may still use it. Testcontainers removes it at the end. */
    @Bean(destroyMethod = "")
    @ServiceConnection
    OracleContainer oracle() {
        return ORACLE;
    }

    @Bean(destroyMethod = "")
    @ServiceConnection(name = "redis")
    GenericContainer<?> redis() {
        return REDIS;
    }
}
