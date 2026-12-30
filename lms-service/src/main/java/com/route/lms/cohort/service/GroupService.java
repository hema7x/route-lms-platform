package com.route.lms.cohort.service;

import com.route.lms.certificate.dto.CloseCohortResponse;
import com.route.lms.certificate.service.CohortClosingService;
import com.route.lms.chat.entity.ChatMessage;
import com.route.lms.chat.repository.ChatMessageRepository;
import com.route.lms.cohort.dto.CohortResponse;
import com.route.lms.cohort.dto.CreateCohortRequest;
import com.route.lms.cohort.dto.GroupResponse;
import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.cohort.repository.CohortRepository;
import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.course.entity.Course;
import com.route.lms.course.entity.CourseArt;
import com.route.lms.course.repository.CourseRepository;
import com.route.lms.enrollment.entity.Enrollment;
import com.route.lms.enrollment.entity.EnrollmentStatus;
import com.route.lms.enrollment.repository.CountById;
import com.route.lms.enrollment.repository.EnrollmentRepository;
import com.route.lms.notification.entity.NotificationType;
import com.route.lms.notification.service.NotificationService;
import com.route.lms.user.dto.PersonResponse;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class GroupService {

    private static final List<EnrollmentStatus> JOINED =
            List.of(EnrollmentStatus.ACTIVE, EnrollmentStatus.PASSED, EnrollmentStatus.FAILED);

    private final CohortRepository cohorts;
    private final CohortService cohortService;
    private final CohortAccess access;
    private final CohortClosingService closing;
    private final CourseRepository courses;
    private final EnrollmentRepository enrollments;
    private final ChatMessageRepository messages;
    private final NotificationService notifications;

    @Transactional(readOnly = true)
    public List<GroupResponse> mine(AuthenticatedUser user) {
        return switch (user.role()) {
            case STUDENT -> {
                List<Enrollment> joined = enrollments.findLearning(user.id()).stream()
                        .filter(e -> e.getStatus() != EnrollmentStatus.WITHDRAWN).toList();
                yield describe(joined.stream().map(Enrollment::getCohort).toList(), joined, user);
            }
            case INSTRUCTOR -> describe(cohorts.findTaughtBy(user.id()), List.of(), user);
            case ADMIN -> describe(cohorts.findAllWithCourse(), List.of(), user);
        };
    }

    @Transactional(readOnly = true)
    public GroupResponse one(Long id, AuthenticatedUser user) {
        Cohort cohort = access.member(id, user);
        List<Enrollment> mine = enrollments.findByStudentIdAndCohortId(user.id(), id).stream().toList();
        GroupResponse group = describe(List.of(cohort), mine, user).getFirst();
        List<PersonResponse> people = enrollments.findRoster(id).stream()
                .filter(e -> e.getStatus() != EnrollmentStatus.WITHDRAWN)
                .map(e -> PersonResponse.from(e.getStudent())).toList();
        return new GroupResponse(group.id(), group.courseId(), group.courseTitle(), group.art(), group.name(),
                group.meets(), group.startDate(), group.endDate(), group.capacity(), group.status(),
                group.instructor(), group.instructorEmail(), group.students(), group.taken(), group.enrollmentId(),
                group.enrollmentStatus(), group.accessActive(), group.unread(), group.lastMessage(), people);
    }

    @Transactional
    public CohortResponse open(CreateCohortRequest request, AuthenticatedUser user) {
        courses.findById(request.courseId()).ifPresent(course -> {
            if (!user.canManageCourseOf(course.getInstructor().getId())) {
                throw new AccessDeniedException("Not the instructor of course " + course.getId());
            }
        });
        return cohortService.open(request);
    }

    @Transactional
    public CohortResponse changeStatus(Long id, CohortStatus next, AuthenticatedUser user) {
        Cohort cohort = access.managed(id, user);
        CohortResponse response = cohortService.changeStatus(id, next);
        notifications.sendToGroup(id, NotificationType.NEWS, cohort.getCourse().getTitle() + ", " + cohort.getName()
                        + (next == CohortStatus.CANCELLED ? " was cancelled." : " has started. Open the first lesson."),
                "/groups/" + id);
        return response;
    }

    @Transactional
    public CloseCohortResponse close(Long id, AuthenticatedUser user) {
        access.managed(id, user);
        return closing.close(id);
    }

    private List<GroupResponse> describe(List<Cohort> list, List<Enrollment> mine, AuthenticatedUser user) {
        if (list.isEmpty()) {
            return List.of();
        }
        List<Long> ids = list.stream().map(Cohort::getId).toList();
        Map<Long, Long> students = CountById.toMap(enrollments.countByCohort(ids, JOINED));
        Map<Long, Long> taken = CountById.toMap(enrollments.countByCohort(ids, List.of(EnrollmentStatus.ACTIVE)));
        Map<Long, Long> unread = user.role() == Role.ADMIN ? Map.of()
                : CountById.toMap(messages.countUnread(ids, user.id()));
        Map<Long, ChatMessage> last = messages.findLast(ids).stream()
                .collect(Collectors.toMap(m -> m.getCohort().getId(), Function.identity()));
        Map<Long, Enrollment> joined = mine.stream()
                .collect(Collectors.toMap(e -> e.getCohort().getId(), Function.identity()));
        return list.stream().map(cohort -> {
            Course course = cohort.getCourse();
            User instructor = course.getInstructor();
            Enrollment enrollment = joined.get(cohort.getId());
            boolean paused = enrollment != null && enrollment.getStatus() == EnrollmentStatus.ACTIVE
                    && !enrollment.isAccessActive();
            ChatMessage message = paused ? null : last.get(cohort.getId());
            return new GroupResponse(cohort.getId(), course.getId(), course.getTitle(), CourseArt.of(course),
                    cohort.getName(), cohort.getMeets(), cohort.getStartDate(), cohort.getEndDate(),
                    cohort.getCapacity(), cohort.getStatus(), PersonResponse.from(instructor), instructor.getEmail(),
                    students.getOrDefault(cohort.getId(), 0L), taken.getOrDefault(cohort.getId(), 0L),
                    enrollment == null ? null : enrollment.getId(),
                    enrollment == null ? null : enrollment.getStatus(),
                    enrollment == null || enrollment.isAccessActive(),
                    paused ? 0 : unread.getOrDefault(cohort.getId(), 0L),
                    message == null ? null : new GroupResponse.LastMessage(message.getAuthor().getId(),
                            message.getAuthor().getFullName(), message.preview(), message.getCreatedAt()), null);
        }).toList();
    }
}
