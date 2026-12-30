package com.route.lms.course;

import com.route.lms.ApiTest;
import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.course.entity.Course;
import com.route.lms.course.entity.CourseStatus;
import com.route.lms.enrollment.entity.Enrollment;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CourseOverviewTests extends ApiTest {

    @Test
    void reviewsRatingsAndSavedCourses() throws Exception {
        User instructor = user("Shop teacher", Role.INSTRUCTOR);
        User learner = user("Shop student", Role.STUDENT);
        String student = token(learner);
        Course good = course("Shop good", instructor, CourseStatus.PUBLISHED, 2);
        Course fresh = course("Shop fresh", instructor, CourseStatus.PUBLISHED, 1);
        Course draft = course("Shop draft", instructor, CourseStatus.DRAFT, 1);
        Enrollment enrollment = enroll(learner, cohort(good, CohortStatus.IN_PROGRESS, 5));
        String path = "/courses/" + good.getId();
        String review = "{\"rating\":4,\"content\":\"Clear\"}";
        assertThat(CourseOverviewTests.<Boolean>read(get(path + "/overview", student), "$.canReview")).isFalse();
        post(path + "/reviews", student, review, 409);
        post("/enrollments/" + enrollment.getId() + "/lessons/" + lessonId(good, 1) + "/complete", student, null, 200);
        post(path + "/reviews", student, "{\"rating\":6,\"content\":\"Clear\"}", 400);
        post(path + "/reviews", student, review, 201);
        post(path + "/reviews", student, review, 409);

        String overview = get(path + "/overview", student);
        assertThat(CourseOverviewTests.<Double>read(overview, "$.rating")).isEqualTo(4.0);
        assertThat(CourseOverviewTests.<List<Boolean>>read(overview, "$.lessons[*].done"))
                .containsExactly(true, false);
        assertThat(CourseOverviewTests.<String>read(overview, "$.groups[0].myStatus")).isEqualTo("ACTIVE");
        call(HttpMethod.GET, "/courses/" + draft.getId() + "/overview", student, null, 404);

        assertThat(CourseOverviewTests.<List<String>>read(get("/courses?q=zz%20shop&sort=rating", student),
                "$.items[*].title")).containsExactly("Zz Shop good", "Zz Shop fresh");
        call(HttpMethod.PUT, "/courses/" + fresh.getId() + "/saved", student, null, 204);
        call(HttpMethod.PUT, "/courses/" + fresh.getId() + "/saved", student, null, 204);
        String saved = get("/courses?saved=true", student);
        assertThat(CourseOverviewTests.<List<String>>read(saved, "$.items[*].title")).containsExactly("Zz Shop fresh");
        assertThat(CourseOverviewTests.<Boolean>read(saved, "$.items[0].saved")).isTrue();
        assertThat(CourseOverviewTests.<Boolean>read(saved, "$.items[0].open")).isFalse();
        Cohort seats = cohort(fresh, CohortStatus.OPEN, 1);
        assertThat(CourseOverviewTests.<Boolean>read(get("/courses?saved=true", student), "$.items[0].open")).isTrue();
        enroll(learner, seats);
        assertThat(CourseOverviewTests.<Boolean>read(get("/courses?saved=true", student), "$.items[0].open")).isFalse();
        call(HttpMethod.DELETE, "/courses/" + fresh.getId() + "/saved", student, null, 204);
        assertThat(CourseOverviewTests.<List<?>>read(get("/courses?saved=true", student), "$.items")).isEmpty();

        assertThat(CourseOverviewTests.<List<?>>read(get("/teaching/courses", token(instructor)), "$")).hasSize(3);
        assertThat(get("/instructors/" + instructor.getId(), student)).contains("Zz Shop good")
                .doesNotContain("Zz Shop draft");
        call(HttpMethod.GET, "/instructors/" + learner.getId(), student, null, 404);
        get("/admin/courses", token(user("Shop admin", Role.ADMIN)));
    }
}
