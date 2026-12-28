package com.route.lms.common.seed;

import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.repository.CohortRepository;
import com.route.lms.course.entity.Course;
import com.route.lms.course.entity.CourseLevel;
import com.route.lms.course.entity.CourseStatus;
import com.route.lms.course.entity.Lesson;
import com.route.lms.course.entity.Tag;
import com.route.lms.course.repository.CourseRepository;
import com.route.lms.course.repository.TagRepository;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import com.route.lms.user.repository.UserRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;

@Slf4j
@Component
@Profile("dev")
@RequiredArgsConstructor
public class DevDataSeeder {

    private final UserRepository users;
    private final TagRepository tags;
    private final CourseRepository courses;
    private final CohortRepository cohorts;
    private final PasswordEncoder passwordEncoder;
    private final TransactionTemplate transaction;

    @Value("${app.seed.password}")
    private String password;

    /** Uses TransactionTemplate because @Transactional has no effect on a @PostConstruct method. */
    @PostConstruct
    void seed() {
        transaction.executeWithoutResult(status -> {
            if (users.count() > 0) {
                log.info("Seed skipped: the database already has data");
                return;
            }
            insert();
            log.info("Seed data created");
        });
    }

    private void insert() {
        String hash = passwordEncoder.encode(password);
        user("Route Admin", "admin@route.test", Role.ADMIN, hash);
        User mona = user("Mona Adel", "mona@route.test", Role.INSTRUCTOR, hash);
        User karim = user("Karim Nabil", "karim@route.test", Role.INSTRUCTOR, hash);
        IntStream.rangeClosed(1, 5)
                .forEach(i -> user("Student " + i, "student" + i + "@route.test", Role.STUDENT, hash));

        Tag java = tags.save(Tag.builder().name("java").build());
        Tag spring = tags.save(Tag.builder().name("spring").build());
        Tag database = tags.save(Tag.builder().name("database").build());

        Course javaCourse = course("Java Fundamentals", "The Java language from the first program to collections.",
                CourseLevel.BEGINNER, mona, null, List.of(java), List.of(
                        lesson(1, "Variables and types", "A variable has a type and a name. int stores whole numbers."),
                        lesson(2, "Classes and objects", "A class is a blueprint. An object is one instance of it."),
                        lesson(3, "Collections", "A List keeps order. A Set has no duplicates. A Map stores pairs.")));
        course("Oracle SQL", "Tables, queries and constraints in Oracle Database.",
                CourseLevel.BEGINNER, karim, null, List.of(database), List.of(
                        lesson(1, "SELECT and WHERE", "SELECT picks the columns. WHERE filters the rows."),
                        lesson(2, "Joins", "INNER JOIN keeps matching rows. LEFT JOIN keeps every row on the left."),
                        lesson(3, "Constraints", "A CHECK constraint rejects rows that break a rule.")));
        course("Spring Boot", "Build REST APIs with Spring Boot and Spring Data JPA.",
                CourseLevel.INTERMEDIATE, mona, javaCourse, List.of(java, spring), List.of(
                        lesson(1, "Dependency injection", "Spring creates the beans and passes them to constructors."),
                        lesson(2, "REST controllers", "@RestController returns the method result as JSON."),
                        lesson(3, "Spring Data JPA", "A repository interface gives you save, findById and more.")));

        LocalDate start = LocalDate.now().plusMonths(1);
        cohorts.save(Cohort.builder().course(javaCourse).name("Java Fundamentals - Next month")
                .startDate(start).endDate(start.plusMonths(2)).capacity(20).build());
    }

    private User user(String name, String email, Role role, String hash) {
        return users.save(User.builder().fullName(name).email(email).password(hash).role(role).build());
    }

    private Course course(String title, String description, CourseLevel level, User instructor, Course prerequisite,
                          List<Tag> courseTags, List<Lesson> lessons) {
        Course course = Course.builder().title(title).description(description).level(level)
                .status(CourseStatus.PUBLISHED).instructor(instructor).prerequisite(prerequisite).build();
        course.getTags().addAll(courseTags);
        lessons.forEach(course::addLesson);
        return courses.save(course);
    }

    private static Lesson lesson(int order, String title, String content) {
        return Lesson.builder().orderIndex(order).title(title).content(content).durationMinutes(45).build();
    }
}
