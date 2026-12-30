package com.route.lms.course.service;

import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.cohort.repository.CohortRepository;
import com.route.lms.common.error.ApiException;
import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.course.dto.CourseOverviewResponse;
import com.route.lms.course.dto.CourseSummaryResponse;
import com.route.lms.course.dto.InstructorResponse;
import com.route.lms.course.dto.ReviewRequest;
import com.route.lms.course.dto.ReviewResponse;
import com.route.lms.course.entity.Course;
import com.route.lms.course.entity.CourseArt;
import com.route.lms.course.entity.CourseReview;
import com.route.lms.course.entity.CourseStatus;
import com.route.lms.course.entity.SavedCourse;
import com.route.lms.course.repository.CourseRepository;
import com.route.lms.course.repository.CourseReviewRepository;
import com.route.lms.course.repository.SavedCourseRepository;
import com.route.lms.enrollment.entity.Enrollment;
import com.route.lms.enrollment.entity.EnrollmentStatus;
import com.route.lms.enrollment.repository.CountById;
import com.route.lms.enrollment.repository.EnrollmentRepository;
import com.route.lms.lesson.dto.LessonOutline;
import com.route.lms.lesson.service.LessonOutlines;
import com.route.lms.notification.entity.NotificationType;
import com.route.lms.notification.service.NotificationService;
import com.route.lms.user.dto.PersonResponse;
import com.route.lms.user.entity.AccountStatus;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import com.route.lms.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CourseOverviewService {

    private final CourseRepository courses;
    private final CohortRepository cohorts;
    private final EnrollmentRepository enrollments;
    private final CourseReviewRepository reviews;
    private final SavedCourseRepository saved;
    private final UserRepository users;
    private final LessonOutlines outlines;
    private final CourseCards cards;
    private final NotificationService notifications;

    @Transactional(readOnly = true)
    public CourseOverviewResponse overview(Long courseId, AuthenticatedUser user) {
        Course course = visible(courseId, user);
        List<Enrollment> mine = enrollments.findByStudentIdAndCohortCourseId(user.id(), courseId);
        Enrollment current = mine.stream().filter(e -> e.getStatus() != EnrollmentStatus.WITHDRAWN).findFirst()
                .orElse(null);
        List<ReviewResponse> reviewList = reviews.findByCourseIdOrderByIdDesc(courseId).stream()
                .map(ReviewResponse::from).toList();
        var lessons = outlines.of(courseId, current == null ? null : current.getId());
        Course prerequisite = course.getPrerequisite();
        BigDecimal grade = prerequisite == null ? null : enrollments
                .findByStudentIdAndCohortCourseId(user.id(), prerequisite.getId()).stream()
                .filter(e -> e.getStatus() == EnrollmentStatus.PASSED).map(Enrollment::getFinalGrade)
                .findFirst().orElse(null);
        return new CourseOverviewResponse(courseId, CourseArt.of(course),
                reviewList.isEmpty() ? null
                        : reviewList.stream().mapToInt(ReviewResponse::rating).average().orElseThrow(),
                CountById.toMap(enrollments.countStudentsByCourse(List.of(courseId))).getOrDefault(courseId, 0L),
                saved.existsByCourseIdAndUserId(courseId, user.id()),
                PersonResponse.from(course.getInstructor()), course.getInstructor().getBio(),
                prerequisite == null ? null
                        : new CourseOverviewResponse.CourseLink(prerequisite.getId(), prerequisite.getTitle()),
                grade,
                courses.findByPrerequisiteIdAndStatus(courseId, CourseStatus.PUBLISHED).stream()
                        .map(c -> new CourseOverviewResponse.CourseLink(c.getId(), c.getTitle())).toList(),
                lessons, groups(courseId, mine), reviewList, current != null,
                current != null && (current.getFinalGrade() != null || lessons.stream().anyMatch(LessonOutline::done))
                        && !reviews.existsByCourseIdAndStudentId(courseId, user.id()));
    }

    @Transactional
    public ReviewResponse review(Long courseId, ReviewRequest request, AuthenticatedUser user) {
        Course course = visible(courseId, user);
        if (!overview(courseId, user).canReview()) {
            throw new ApiException(HttpStatus.CONFLICT, "CANNOT_REVIEW",
                    "Finish a lesson of this course first. You can review it once");
        }
        CourseReview review = reviews.saveAndFlush(CourseReview.builder().course(course)
                .student(users.findById(user.id()).orElseThrow())
                .rating(request.rating()).content(request.content().strip()).build());
        notifications.send(course.getInstructor(), NotificationType.OTHER,
                review.getStudent().getFullName() + " reviewed " + course.getTitle() + ".", "/courses/" + courseId);
        return ReviewResponse.from(review);
    }

    @Transactional
    public void save(Long courseId, AuthenticatedUser user) {
        Course course = visible(courseId, user);
        if (!saved.existsByCourseIdAndUserId(courseId, user.id())) {
            saved.save(SavedCourse.builder().course(course).user(users.getReferenceById(user.id())).build());
        }
    }

    @Transactional
    public void forget(Long courseId, AuthenticatedUser user) {
        saved.remove(courseId, user.id());
    }

    @Transactional(readOnly = true)
    public InstructorResponse instructor(Long id, Long viewerId) {
        User instructor = users.findById(id)
                .filter(u -> u.getRole() == Role.INSTRUCTOR && u.getStatus() == AccountStatus.ACTIVE)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INSTRUCTOR_NOT_FOUND",
                        "Instructor not found"));
        List<Course> published = courses.findByInstructorIdOrderByIdDesc(id).stream()
                .filter(c -> c.getStatus() == CourseStatus.PUBLISHED).toList();
        return new InstructorResponse(id, instructor.getFullName(), PersonResponse.photoUrl(instructor),
                instructor.getBio(), reviews.averageOf(id), enrollments.countStudentsOf(id),
                cards.describe(published, viewerId));
    }

    @Transactional(readOnly = true)
    public List<CourseSummaryResponse> taughtBy(Long instructorId) {
        return cards.describe(courses.findByInstructorIdOrderByIdDesc(instructorId), instructorId);
    }

    @Transactional(readOnly = true)
    public List<CourseSummaryResponse> all(Long adminId) {
        return cards.describe(courses.findAllByOrderByIdDesc(), adminId);
    }

    private List<CourseOverviewResponse.GroupOffer> groups(Long courseId, List<Enrollment> mine) {
        List<Cohort> open = cohorts.findByCourseIdAndStatusInOrderByStartDateAsc(courseId,
                List.of(CohortStatus.OPEN, CohortStatus.IN_PROGRESS));
        Map<Long, Long> taken = open.isEmpty() ? Map.of() : CountById.toMap(
                enrollments.countByCohort(open.stream().map(Cohort::getId).toList(), List.of(EnrollmentStatus.ACTIVE)));
        Map<Long, EnrollmentStatus> status = mine.stream()
                .collect(Collectors.toMap(e -> e.getCohort().getId(), Enrollment::getStatus));
        return open.stream().map(c -> new CourseOverviewResponse.GroupOffer(c.getId(), c.getName(), c.getMeets(),
                c.getStartDate(), c.getEndDate(), c.getStatus(), taken.getOrDefault(c.getId(), 0L), c.getCapacity(),
                status.get(c.getId()))).toList();
    }

    private Course visible(Long courseId, AuthenticatedUser user) {
        return courses.findById(courseId)
                .filter(c -> c.getStatus() != CourseStatus.DRAFT
                        || user.canManageCourseOf(c.getInstructor().getId()))
                .orElseThrow(CourseReader::notFound);
    }
}
