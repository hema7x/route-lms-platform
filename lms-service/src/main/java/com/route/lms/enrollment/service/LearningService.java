package com.route.lms.enrollment.service;

import com.route.lms.certificate.entity.Certificate;
import com.route.lms.certificate.repository.CertificateRepository;
import com.route.lms.cohort.entity.Cohort;
import com.route.lms.course.entity.Course;
import com.route.lms.course.entity.CourseArt;
import com.route.lms.course.entity.Lesson;
import com.route.lms.course.repository.LessonRepository;
import com.route.lms.enrollment.dto.LearningItem;
import com.route.lms.enrollment.dto.LearningVideo;
import com.route.lms.enrollment.entity.Enrollment;
import com.route.lms.enrollment.entity.EnrollmentStatus;
import com.route.lms.enrollment.repository.CompletedLesson;
import com.route.lms.enrollment.repository.EnrollmentRepository;
import com.route.lms.enrollment.repository.LessonProgressRepository;
import com.route.lms.user.dto.PersonResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LearningService {

    private final EnrollmentRepository enrollments;
    private final LessonRepository lessons;
    private final LessonProgressRepository progress;
    private final CertificateRepository certificates;

    @Transactional(readOnly = true)
    public List<LearningItem> of(Long studentId) {
        List<Enrollment> mine = enrollments.findLearning(studentId);
        if (mine.isEmpty()) {
            return List.of();
        }
        Map<Long, Set<Long>> done = completed(studentId);
        Map<Long, List<Lesson>> byCourse = lessons.findByCourseIdInOrderByOrderIndexAsc(mine.stream()
                        .map(e -> e.getCohort().getCourse().getId()).collect(Collectors.toSet())).stream()
                .collect(Collectors.groupingBy(lesson -> lesson.getCourse().getId()));
        Map<Long, String> codes = certificates.findByEnrollmentStudentIdOrderByIdDesc(studentId).stream()
                .collect(Collectors.toMap(c -> c.getEnrollment().getId(), Certificate::getVerificationCode));
        return mine.stream().map(e -> {
            Cohort cohort = e.getCohort();
            Course course = cohort.getCourse();
            List<Lesson> all = byCourse.getOrDefault(course.getId(), List.of());
            Set<Long> finished = done.getOrDefault(e.getId(), Set.of());
            Lesson next = all.stream().filter(lesson -> !finished.contains(lesson.getId())).findFirst().orElse(null);
            return new LearningItem(e.getId(), cohort.getId(), cohort.getName(), cohort.getStatus(),
                    cohort.getStartDate(), course.getId(), course.getTitle(), CourseArt.of(course),
                    PersonResponse.from(course.getInstructor()), e.getStatus(), e.isAccessActive(), finished.size(),
                    all.size(), Progress.percent(finished.size(), all.size()), next == null ? null : next.getId(),
                    next == null ? null : next.getTitle(), e.getFinalGrade(), codes.get(e.getId()));
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<LearningVideo> videosOf(Long studentId) {
        Map<Long, Enrollment> byCourse = new LinkedHashMap<>();
        enrollments.findLearning(studentId).stream()
                .filter(e -> e.getStatus() != EnrollmentStatus.WITHDRAWN)
                .forEach(e -> byCourse.merge(e.getCohort().getCourse().getId(), e,
                        (first, second) -> rank(second) < rank(first) ? second : first));
        byCourse.values().removeIf(e -> e.getStatus() == EnrollmentStatus.ACTIVE && !e.isAccessActive());
        if (byCourse.isEmpty()) {
            return List.of();
        }
        Map<Long, Set<Long>> done = completed(studentId);
        Map<Long, List<Lesson>> videos = lessons.findByCourseIdInOrderByOrderIndexAsc(byCourse.keySet()).stream()
                .filter(Lesson::hasVideo)
                .collect(Collectors.groupingBy(lesson -> lesson.getCourse().getId()));
        return byCourse.values().stream().flatMap(e -> {
            Course course = e.getCohort().getCourse();
            Set<Long> finished = done.getOrDefault(e.getId(), Set.of());
            return videos.getOrDefault(course.getId(), List.of()).stream()
                    .map(lesson -> new LearningVideo(lesson.getId(), lesson.getTitle(), lesson.getDurationMinutes(),
                            course.getId(), course.getTitle(), CourseArt.of(course), lesson.getYoutubeId(),
                            lesson.getDriveId(), finished.contains(lesson.getId())));
        }).toList();
    }

    private static int rank(Enrollment enrollment) {
        if (enrollment.getStatus() != EnrollmentStatus.ACTIVE) {
            return 2;
        }
        return enrollment.isAccessActive() ? 0 : 1;
    }

    private Map<Long, Set<Long>> completed(Long studentId) {
        return progress.findCompletedOf(studentId).stream()
                .collect(Collectors.groupingBy(CompletedLesson::enrollmentId,
                        Collectors.mapping(CompletedLesson::lessonId, Collectors.toSet())));
    }
}
