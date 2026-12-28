package com.route.lms.enrollment.event;

/** Published after a student enrolls. The enrollment service does not know who listens. */
public record EnrollmentConfirmed(Long enrollmentId, String studentName, String studentEmail, String courseTitle,
                                  String cohortName) {
}
