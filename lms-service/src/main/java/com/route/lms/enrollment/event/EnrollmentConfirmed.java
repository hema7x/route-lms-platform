package com.route.lms.enrollment.event;

/** Published after a student enrolls. The enrollment service does not know who listens. */
public record EnrollmentConfirmed(Long enrollmentId, String studentName, String courseTitle, String cohortName) {
}
