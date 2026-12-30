package com.route.lms.enrollment.service;

import com.route.lms.assignment.repository.AssignmentRepository;
import com.route.lms.assignment.repository.SubmissionRepository;
import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.cohort.repository.CohortRepository;
import com.route.lms.cohort.service.CohortAccess;
import com.route.lms.common.error.ApiException;
import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.course.entity.Course;
import com.route.lms.course.repository.CourseNumbers;
import com.route.lms.course.repository.LessonRepository;
import com.route.lms.enrollment.dto.StudentEntry;
import com.route.lms.enrollment.dto.StudentPageResponse;
import com.route.lms.enrollment.entity.Enrollment;
import com.route.lms.enrollment.entity.EnrollmentStatus;
import com.route.lms.enrollment.repository.CountById;
import com.route.lms.enrollment.repository.EnrollmentRepository;
import com.route.lms.enrollment.repository.LessonProgressRepository;
import com.route.lms.notification.entity.NotificationType;
import com.route.lms.notification.service.NotificationService;
import com.route.lms.user.dto.PersonResponse;
import com.route.lms.user.entity.AccountStatus;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import com.route.lms.user.repository.UserRepository;
import com.route.lms.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StudentsService {

    private final EnrollmentRepository enrollments;
    private final CohortRepository cohorts;
    private final CohortAccess access;
    private final LessonRepository lessons;
    private final LessonProgressRepository progress;
    private final AssignmentRepository assignments;
    private final SubmissionRepository submissions;
    private final UserRepository users;
    private final NotificationService notifications;

    @Transactional(readOnly = true)
    public List<StudentEntry> ofCohort(Long cohortId, AuthenticatedUser user) {
        access.managed(cohortId, user);
        return describe(enrollments.findRoster(cohortId));
    }

    @Transactional(readOnly = true)
    public List<StudentEntry> ofInstructor(Long instructorId) {
        return describe(enrollments.findTaughtBy(instructorId));
    }

    @Transactional(readOnly = true)
    public StudentPageResponse student(Long studentId, Long instructorId) {
        List<Enrollment> mine = enrollments.findTaughtBy(instructorId).stream()
                .filter(e -> e.getStudent().getId().equals(studentId)).toList();
        if (mine.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "STUDENT_NOT_FOUND", "Student not found");
        }
        User student = mine.getFirst().getStudent();
        return new StudentPageResponse(PersonResponse.from(student), student.getEmail(), student.getPhone(),
                student.getBio(), describe(mine), submissions.findWorkFor(studentId, instructorId).stream()
                .map(s -> new StudentPageResponse.Work(s.getId(), s.getAssignment().getId(),
                        s.getAssignment().getTitle(), s.getSubmittedAt(), s.getFinalScore(),
                        s.getAssignment().getMaxScore()))
                .toList());
    }

    @Transactional
    public StudentEntry add(Long cohortId, String email, AuthenticatedUser user) {
        access.managed(cohortId, user);
        Cohort cohort = cohorts.findForUpdateById(cohortId).orElseThrow();
        if (cohort.getStatus() != CohortStatus.OPEN && cohort.getStatus() != CohortStatus.IN_PROGRESS) {
            throw new ApiException(HttpStatus.CONFLICT, "COHORT_ENDED", "This cohort has ended");
        }
        User student = users.findByEmail(UserService.normalizeEmail(email))
                .filter(u -> u.getRole() == Role.STUDENT && u.getStatus() == AccountStatus.ACTIVE)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "STUDENT_NOT_FOUND",
                        "No student has this email. Ask them to register first"));
        Course course = cohort.getCourse();
        List<Enrollment> existing = enrollments.findByStudentIdAndCohortCourseId(student.getId(), course.getId());
        if (existing.stream().anyMatch(e -> e.getStatus() == EnrollmentStatus.ACTIVE)) {
            throw new ApiException(HttpStatus.CONFLICT, "ALREADY_ENROLLED",
                    "This student is already in a group for this course");
        }
        if (enrollments.countByCohortIdAndStatus(cohortId, EnrollmentStatus.ACTIVE) >= cohort.getCapacity()) {
            throw new ApiException(HttpStatus.CONFLICT, "COHORT_FULL", "This cohort has no free seats");
        }
        Enrollment enrollment = existing.stream().filter(e -> e.getCohort().getId().equals(cohortId)).findFirst()
                .orElseGet(() -> Enrollment.builder().student(student).cohort(cohort).build());
        enrollment.setStatus(EnrollmentStatus.ACTIVE);
        enrollment.setAccessActive(true);
        enrollments.saveAndFlush(enrollment);
        notifications.send(student, NotificationType.NEWS, course.getInstructor().getFullName() + " added you to "
                + course.getTitle() + ", " + cohort.getName() + ".", "/groups/" + cohortId);
        return describe(List.of(enrollment)).getFirst();
    }

    @Transactional
    public void remove(Long enrollmentId, AuthenticatedUser user) {
        Enrollment enrollment = managed(enrollmentId, user);
        enrollment.setStatus(EnrollmentStatus.WITHDRAWN);
        Cohort cohort = enrollment.getCohort();
        notifications.send(enrollment.getStudent(), NotificationType.OTHER, "You were removed from "
                + cohort.getCourse().getTitle() + ", " + cohort.getName() + ".", "/home");
    }

    @Transactional
    public StudentEntry setAccess(Long enrollmentId, boolean active, AuthenticatedUser user) {
        Enrollment enrollment = managed(enrollmentId, user);
        if (enrollment.isAccessActive() != active) {
            enrollment.setAccessActive(active);
            Cohort cohort = enrollment.getCohort();
            String name = cohort.getCourse().getTitle() + ", " + cohort.getName() + ".";
            notifications.send(enrollment.getStudent(), NotificationType.OTHER,
                    (active ? "You are active again in " : "Your instructor paused your access to ") + name,
                    active ? "/groups/" + cohort.getId() : "/home");
        }
        return describe(List.of(enrollment)).getFirst();
    }

    private Enrollment managed(Long enrollmentId, AuthenticatedUser user) {
        Enrollment enrollment = enrollments.findForUpdateById(enrollmentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ENROLLMENT_NOT_FOUND",
                        "Enrollment not found"));
        access.managed(enrollment.getCohort().getId(), user);
        if (enrollment.getStatus() != EnrollmentStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT, "ENROLLMENT_NOT_ACTIVE", "This enrollment is not active");
        }
        return enrollment;
    }

    private List<StudentEntry> describe(List<Enrollment> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        List<Long> ids = list.stream().map(Enrollment::getId).toList();
        Set<Long> cohortIds = list.stream().map(e -> e.getCohort().getId()).collect(Collectors.toSet());
        Set<Long> courseIds = list.stream().map(e -> e.getCohort().getCourse().getId()).collect(Collectors.toSet());
        Map<Long, Long> completed = CountById.toMap(progress.countByEnrollments(ids));
        Map<Long, CourseNumbers> numbers = lessons.count(courseIds).stream()
                .collect(Collectors.toMap(CourseNumbers::id, Function.identity()));
        Map<Long, Long> given = CountById.toMap(assignments.countByCohorts(cohortIds));
        Map<Long, Long> submitted = CountById.toMap(submissions.countByEnrollments(ids));
        return list.stream().map(e -> {
            Cohort cohort = e.getCohort();
            Course course = cohort.getCourse();
            CourseNumbers number = numbers.get(course.getId());
            long total = number == null ? 0 : number.lessons();
            long done = completed.getOrDefault(e.getId(), 0L);
            return new StudentEntry(e.getId(), PersonResponse.from(e.getStudent()), e.getStudent().getEmail(),
                    cohort.getId(), cohort.getName(), cohort.getStatus(), course.getId(), course.getTitle(),
                    e.getStatus(), e.isAccessActive(), done, total, Progress.percent(done, total),
                    submitted.getOrDefault(e.getId(), 0L), given.getOrDefault(cohort.getId(), 0L),
                    e.getFinalGrade());
        }).toList();
    }
}
