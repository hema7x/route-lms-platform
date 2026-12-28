package com.route.lms.course;

import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.course.dto.CourseDetailsResponse;
import com.route.lms.course.dto.CourseRequest;
import com.route.lms.course.dto.LessonRequest;
import com.route.lms.course.entity.CourseLevel;
import com.route.lms.course.entity.CourseStatus;
import com.route.lms.course.repository.CourseRepository;
import com.route.lms.course.service.CourseService;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import com.route.lms.user.repository.UserRepository;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.DynamicPropertyRegistrar;
import redis.embedded.RedisServer;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Not transactional: the cache changes only when a transaction commits. The data is deleted afterwards. */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class CourseCacheTests {

    @TestConfiguration
    static class EmbeddedRedis {

        @Bean(initMethod = "start", destroyMethod = "stop")
        RedisServer redisServer() throws IOException {
            try (ServerSocket free = new ServerSocket(0)) {
                return new RedisServer(free.getLocalPort());
            }
        }

        @Bean
        DynamicPropertyRegistrar redisProperties(RedisServer server) {
            return registry -> {
                registry.add("spring.data.redis.host", () -> "localhost");
                registry.add("spring.data.redis.port", () -> server.ports().getFirst());
            };
        }
    }

    @Autowired CourseService courseService;
    @Autowired CourseRepository courses;
    @Autowired UserRepository users;
    @Autowired StringRedisTemplate redis;
    @Autowired EntityManagerFactory emf;

    private User owner;
    private AuthenticatedUser user;
    private Long id;

    @BeforeEach
    void setUp() {
        owner = users.save(User.builder().fullName("Cache Owner").email("cache-owner@example.test")
                .password("unused").role(Role.INSTRUCTOR).build());
        user = new AuthenticatedUser(owner.getId(), Role.INSTRUCTOR);
        id = courseService.create(request("Zz Cache course"), user).id();
        courseService.addLesson(id, new LessonRequest("L1", "text", 1, 5), user);
    }

    @AfterEach
    void cleanUp() {
        if (id != null) {
            courses.deleteById(id);
        }
        users.delete(owner);
    }

    @Test
    void secondReadComesFromRedisWithoutSql() {
        CourseDetailsResponse first = courseService.details(id, user);
        Statistics statistics = emf.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        assertThat(courseService.details(id, user)).isEqualTo(first);
        assertThat(statistics.getPrepareStatementCount()).isZero();
        assertThat(redis.getExpire("courses::" + id)).isBetween(590L, 600L);
    }

    @Test
    void everyChangeRemovesTheCachedCourse() {
        assertThat(courseService.details(id, user).lessons()).hasSize(1);
        courseService.addLesson(id, new LessonRequest("L2", "text", 2, 5), user);
        assertThat(courseService.details(id, user).lessons()).hasSize(2);
        courseService.update(id, request("Zz Cache renamed"), user);
        assertThat(courseService.details(id, user).title()).isEqualTo("Zz Cache renamed");
        courseService.publish(id, user);
        assertThat(courseService.details(id, user).status()).isEqualTo(CourseStatus.PUBLISHED);
        courseService.archive(id, user);
        assertThat(courseService.details(id, user).status()).isEqualTo(CourseStatus.ARCHIVED);
    }

    private static CourseRequest request(String title) {
        return new CourseRequest(title, "d", CourseLevel.BEGINNER, null, List.of());
    }
}
