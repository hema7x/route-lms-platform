package com.route.lms.common.seed;

import com.route.lms.assignment.entity.Assignment;
import com.route.lms.assignment.entity.LatePolicy;
import com.route.lms.assignment.entity.Submission;
import com.route.lms.assignment.entity.SubmissionStatus;
import com.route.lms.chat.entity.ChatMessage;
import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.cohort.repository.CohortRepository;
import com.route.lms.course.entity.Course;
import com.route.lms.course.entity.CourseLevel;
import com.route.lms.course.entity.CourseStatus;
import com.route.lms.course.entity.Lesson;
import com.route.lms.course.entity.Tag;
import com.route.lms.course.repository.CourseRepository;
import com.route.lms.course.repository.TagRepository;
import com.route.lms.enrollment.entity.Enrollment;
import com.route.lms.enrollment.entity.LessonProgress;
import com.route.lms.lesson.entity.QuizQuestion;
import com.route.lms.schedule.entity.Announcement;
import com.route.lms.schedule.entity.LiveClass;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import com.route.lms.user.repository.UserRepository;
import jakarta.annotation.PostConstruct;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;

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
    private final EntityManager entityManager;

    @Value("${app.seed.password}")
    private String password;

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
        User omar = user("Omar Hassan", "student1@route.test", Role.STUDENT, hash);
        User salma = user("Salma Tarek", "student2@route.test", Role.STUDENT, hash);
        User youssef = user("Youssef Ali", "student3@route.test", Role.STUDENT, hash);
        user("Nour Samir", "student4@route.test", Role.STUDENT, hash);
        user("Laila Fathy", "student5@route.test", Role.STUDENT, hash);

        Tag java = tags.save(Tag.builder().name("java").build());
        Tag spring = tags.save(Tag.builder().name("spring").build());
        Tag database = tags.save(Tag.builder().name("database").build());

        Course javaCourse = course("Java Fundamentals", "The Java language from the first program to collections.",
                CourseLevel.BEGINNER, mona, null, List.of(java), List.of(
                        lesson(1, "Variables and types", "eIrMbAQSU34",
                                "A variable has a type and a name. int stores whole numbers."),
                        lesson(2, "Classes and objects", "pTB0EiLXUC8",
                                "A class is a blueprint. An object is one instance of it."),
                        lesson(3, "Collections", null,
                                "A List keeps order. A Set has no duplicates. A Map stores pairs.")));
        Course sql = course("Oracle SQL", "Tables, queries and constraints in Oracle Database.",
                CourseLevel.BEGINNER, karim, null, List.of(database), List.of(
                        lesson(1, "SELECT and WHERE", "HXV3zeQKqGY",
                                "SELECT picks the columns. WHERE filters the rows."),
                        lesson(2, "Joins", "9yeOJ0ZMUYw",
                                "INNER JOIN keeps matching rows. LEFT JOIN keeps every row on the left."),
                        lesson(3, "Constraints", null,
                                "A CHECK constraint rejects rows that break a rule.")));
        Course boot = course("Spring Boot", "Build REST APIs with Spring Boot and Spring Data JPA.",
                CourseLevel.INTERMEDIATE, mona, javaCourse, List.of(java, spring), List.of(
                        lesson(1, "Dependency injection", "9SGDpanrc8U",
                                "Spring creates the beans and passes them to constructors."),
                        lesson(2, "REST controllers", null,
                                "@RestController returns the method result as JSON."),
                        lesson(3, "Spring Data JPA", null,
                                "A repository interface gives you save, findById and more.")));

        detail(javaCourse, "1200",
                "This course takes you from your first line of Java to small programs "
                        + "that use classes and collections.\n\n"
                        + "Every lesson has a written summary, and you practice with your group. "
                        + "By the end you can read Java code with confidence and write your own.",
                List.of("Declare variables and pick the right type",
                        "Write classes and create objects",
                        "Store data in lists, sets and maps"),
                List.of("Beginners who never wrote code before",
                        "Students who want to continue to Spring Boot"),
                List.of("A computer with Java 21",
                        "No programming experience is needed"));
        detail(sql, "950",
                "Learn to ask a database the right question. You start with one table, "
                        + "then join several tables and protect the data with constraints.\n\n"
                        + "The examples use Oracle Database, and most of what you learn also works in other databases.",
                List.of("Select and filter rows",
                        "Join two or more tables",
                        "Protect data with constraints"),
                List.of("Beginners in databases",
                        "Developers who write queries at work"),
                List.of("A computer that can run Oracle Database Free"));
        detail(boot, "1800",
                "Build a real REST API with Spring Boot, one layer at a time.\n\n"
                        + "You learn how Spring creates and connects objects, how a controller "
                        + "answers a request, and how Spring Data JPA saves your entities.",
                List.of("Connect classes with dependency injection",
                        "Write REST controllers that return JSON",
                        "Save and read data with Spring Data JPA"),
                List.of("Java developers who want to build web services"),
                List.of("Pass Java Fundamentals first",
                        "A code editor, such as IntelliJ IDEA"));
        mona.setBio("Java developer and instructor. Teaches Java and Spring Boot step by "
                        + "step, with small programs in every lesson.");
        karim.setBio("Database developer and instructor. Teaches SQL and Oracle Database through practical queries.");

        LocalDate start = LocalDate.now().plusMonths(1);
        cohorts.save(Cohort.builder().course(javaCourse).name("Java Fundamentals - Next month")
                .startDate(start).endDate(start.plusMonths(2)).capacity(20).build());

        running(sql, karim, List.of(omar, salma, youssef));
    }

    private void running(Course course, User instructor, List<User> students) {
        LocalDate today = LocalDate.now();
        Cohort group = save(Cohort.builder().course(course).name("Evening group").meets("Sat and Tue, 7 to 9 PM")
                .startDate(today.minusWeeks(2)).endDate(today.plusWeeks(6)).capacity(25)
                .status(CohortStatus.IN_PROGRESS).build());
        save(Cohort.builder().course(course).name("Morning group").meets("Mon and Wed, 10 AM to 12 PM")
                .startDate(today.plusWeeks(2)).endDate(today.plusWeeks(10)).capacity(25)
                .status(CohortStatus.OPEN).build());
        List<Lesson> lessons = course.getLessons().stream()
                .sorted(Comparator.comparing(Lesson::getOrderIndex)).toList();
        for (int i = 0; i < students.size(); i++) {
            Enrollment enrollment = save(Enrollment.builder().student(students.get(i)).cohort(group).build());
            lessons.stream().limit(i).forEach(lesson ->
                    save(LessonProgress.builder().enrollment(enrollment).lesson(lesson).build()));
        }
        save(QuizQuestion.builder().lesson(lessons.getFirst()).question("Which clause filters the rows?")
                .options(List.of("SELECT", "WHERE", "FROM")).answerIndex(1).build());
        save(QuizQuestion.builder().lesson(lessons.getFirst()).question("Which clause picks the columns?")
                .options(List.of("SELECT", "WHERE")).answerIndex(0).build());

        LocalDateTime due = today.plusDays(5).atTime(23, 59);
        save(assignment(group, "Design a library schema", "Write the tables, keys and constraints.", due));
        Assignment joins = save(assignment(group, "Write five joins",
                "Use INNER and LEFT JOIN on the sample tables.", today.minusDays(3).atTime(23, 59)));
        save(Submission.builder().assignment(joins).student(students.get(1)).late(false)
                .submittedAt(joins.getDueAt().minusHours(5))
                .content("SELECT s.name, c.title FROM students s LEFT JOIN courses c ON c.id = s.course_id;")
                .score(new BigDecimal("90")).finalScore(new BigDecimal("90"))
                .feedback("Clear queries and good names.").status(SubmissionStatus.GRADED).build());
        save(Submission.builder().assignment(joins).student(students.get(2)).late(true)
                .submittedAt(joins.getDueAt().plusHours(2))
                .content("SELECT * FROM students INNER JOIN courses ON courses.id = students.course_id;").build());

        save(Announcement.builder().cohort(group).author(instructor)
                .content("Bring your questions about joins to the next live class.").build());
        save(LiveClass.builder().cohort(group).title("Joins, live practice")
                .startsAt(today.plusDays(2).atTime(LocalTime.of(19, 0)))
                .url("https://meet.google.com/").build());
        save(ChatMessage.builder().cohort(group).author(instructor)
                .content("Welcome everyone. Ask anything here.").build());
        save(ChatMessage.builder().cohort(group).author(students.get(1))
                .content("Thanks! Is the first assignment open?").build());
    }

    private static Assignment assignment(Cohort group, String title, String description, LocalDateTime due) {
        return Assignment.builder().cohort(group).title(title).description(description).maxScore(100).dueAt(due)
                .latePolicy(LatePolicy.FIXED_PENALTY).penaltyPercent(20).build();
    }

    private <T> T save(T entity) {
        entityManager.persist(entity);
        return entity;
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

    private static void detail(Course course, String price, String about, List<String> learn, List<String> audience,
                               List<String> requirements) {
        course.setPrice(new BigDecimal(price));
        course.setAbout(about);
        course.setLearn(learn);
        course.setAudience(audience);
        course.setRequirements(requirements);
    }

    private static Lesson lesson(int order, String title, String youtubeId, String content) {
        return Lesson.builder().orderIndex(order).title(title).content(content).youtubeId(youtubeId)
                .durationMinutes(45).build();
    }
}
