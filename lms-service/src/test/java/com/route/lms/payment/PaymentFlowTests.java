package com.route.lms.payment;

import com.route.lms.ApiTest;
import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.course.entity.Course;
import com.route.lms.course.entity.CourseStatus;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentFlowTests extends ApiTest {

    private static final byte[] IMAGE = {1, 2, 3};

    @Test
    void onlyTheAdministrationReviewsAReceiptAndApprovalEnrolls() throws Exception {
        String teacher = token(user("Pay teacher", Role.INSTRUCTOR));
        String admin = token(user("Pay admin", Role.ADMIN));
        String student = token(user("Pay student", Role.STUDENT));
        String other = token(user("Pay other", Role.STUDENT));
        Cohort cohort = paidCohort("Paid", 1);
        String group = "/cohorts/" + cohort.getId();
        em.createQuery("delete from PaymentSettings").executeUpdate();

        post(group + "/enrollments", student, null, 402);
        assertThat(get(group + "/checkout", student)).contains("has not added the transfer details");
        int receipt = upload("receipt.png", "image/png", IMAGE, student);
        post(group + "/payments", student, file(receipt), 409);
        call(HttpMethod.PUT, "/admin/payment-settings", student, "{\"instructions\":\"Mine\"}", 403);
        call(HttpMethod.PUT, "/admin/payment-settings", teacher, "{\"instructions\":\"Mine\"}", 403);
        call(HttpMethod.PUT, "/admin/payment-settings", admin, "{\"instructions\":\"Test wallet\"}", 200);
        String checkout = get(group + "/checkout", student);
        assertThat(PaymentFlowTests.<String>read(checkout, "$.instructions")).isEqualTo("Test wallet");
        assertThat(PaymentFlowTests.<String>read(checkout, "$.blocked")).isNull();

        post(group + "/payments", student, "{}", 400);
        post(group + "/payments", other, file(receipt), 404);
        post(group + "/payments", student, file(upload("a.pdf", "application/pdf", IMAGE, student)), 422);
        int id = read(post(group + "/payments", student, file(receipt), 201), "$.id");
        post(group + "/payments", student, file(receipt), 409);
        assertThat(get(group + "/checkout", other)).contains("no free seats");
        post(group + "/payments", other, file(upload("b.png", "image/png", IMAGE, other)), 409);

        call(HttpMethod.GET, "/payments", teacher, null, 403);
        assertThat(PaymentFlowTests.<List<Integer>>read(get("/payments", other), "$[*].id")).isEmpty();
        assertThat(PaymentFlowTests.<List<Integer>>read(get("/payments", admin), "$[*].id")).contains(id);
        assertThat(PaymentFlowTests.<Integer>read(get("/badges", admin), "$.payments")).isPositive();
        assertThat(PaymentFlowTests.<Integer>read(get("/badges", teacher), "$.payments")).isZero();
        assertThat(get("/notifications", admin)).contains("sent a payment for");

        post("/payments/" + id + "/approve", teacher, null, 403);
        post("/payments/" + id + "/approve", student, null, 403);
        assertThat(PaymentFlowTests.<String>read(post("/payments/" + id + "/approve", admin, null, 200),
                "$.status")).isEqualTo("APPROVED");
        post("/payments/" + id + "/approve", admin, null, 409);
        assertThat(get("/enrollments/me", student)).contains("ACTIVE");
        assertThat(get("/notifications", student)).contains("is approved");
    }

    @Test
    void aRejectedStudentSeesTheReasonAndSendsAgain() throws Exception {
        String admin = token(user("Reject admin", Role.ADMIN));
        String student = token(user("Reject student", Role.STUDENT));
        Cohort cohort = paidCohort("Rejected", 5);
        String group = "/cohorts/" + cohort.getId();
        call(HttpMethod.PUT, "/admin/payment-settings", admin, "{\"instructions\":\"Test wallet\"}", 200);
        String receipt = file(upload("receipt.jpg", "image/jpeg", IMAGE, student));
        int id = read(post(group + "/payments", student, receipt, 201), "$.id");
        post("/payments/" + id + "/reject", admin, "{\"reason\":\" \"}", 400);
        post("/payments/" + id + "/reject", student, "{\"reason\":\"No\"}", 403);
        post("/payments/" + id + "/reject", admin, "{\"reason\":\"Wrong amount\"}", 200);
        assertThat(get(group + "/checkout", student)).contains("Wrong amount", "REJECTED");
        assertThat(get("/enrollments/me", student)).isEqualTo("[]");

        int again = read(post(group + "/payments", student, receipt, 201), "$.id");
        em.find(Cohort.class, cohort.getId()).setStatus(CohortStatus.IN_PROGRESS);
        post("/payments/" + again + "/approve", admin, null, 200);
        assertThat(get("/enrollments/me", student)).contains("ACTIVE");
    }

    @Test
    void aFreeCourseNeedsNoPayment() throws Exception {
        String student = token(user("Free student", Role.STUDENT));
        User teacher = user("Free teacher", Role.INSTRUCTOR);
        Cohort cohort = cohort(course("Free", teacher, CourseStatus.PUBLISHED, 1), CohortStatus.OPEN, 5);
        String group = "/cohorts/" + cohort.getId();
        assertThat(get(group + "/checkout", student)).contains("This course is free");
        post(group + "/enrollments", student, null, 201);
    }

    private Cohort paidCohort(String title, int capacity) {
        Course course = course(title, user(title + " owner", Role.INSTRUCTOR), CourseStatus.PUBLISHED, 1);
        course.setPrice(new BigDecimal("500"));
        return cohort(course, CohortStatus.OPEN, capacity);
    }

    private static String file(int id) {
        return "{\"fileId\":" + id + "}";
    }
}
