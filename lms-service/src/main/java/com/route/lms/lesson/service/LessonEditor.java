package com.route.lms.lesson.service;

import com.route.lms.assistant.dao.LessonChunkDao;
import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.cohort.repository.CohortRepository;
import com.route.lms.common.config.CacheConfig;
import com.route.lms.common.error.ApiException;
import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.course.entity.Course;
import com.route.lms.course.entity.CourseStatus;
import com.route.lms.course.entity.Lesson;
import com.route.lms.course.repository.CourseRepository;
import com.route.lms.course.repository.LessonRepository;
import com.route.lms.enrollment.repository.LessonProgressRepository;
import com.route.lms.file.entity.StoredFile;
import com.route.lms.file.repository.StoredFileRepository;
import com.route.lms.file.service.FileService;
import com.route.lms.file.service.FileStorage;
import com.route.lms.lesson.dto.QuizQuestionRequest;
import com.route.lms.lesson.dto.UpdateLessonRequest;
import com.route.lms.lesson.dto.VideoRequest;
import com.route.lms.lesson.entity.QuizQuestion;
import com.route.lms.lesson.repository.QuizAttemptRepository;
import com.route.lms.lesson.repository.QuizQuestionRepository;
import com.route.lms.notification.entity.NotificationType;
import com.route.lms.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.CacheManager;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LessonEditor {

    private static final Pattern YOUTUBE = Pattern.compile(
            "(?:youtu\\.be/|youtube\\.com/(?:watch\\?(?:.*&)?v=|embed/|shorts/|live/))([\\w-]{11})");
    private static final Pattern DRIVE = Pattern.compile(
            "(?:drive|docs)\\.google\\.com/(?:file/(?:u/\\d+/)?d/|(?:open|uc)\\?(?:.*&)?id=)([\\w-]{20,100})");
    private static final int PARKED = 1_000_000;

    private final LessonAccess access;
    private final LessonRepository lessons;
    private final LessonProgressRepository progress;
    private final LessonChunkDao chunks;
    private final CourseRepository courses;
    private final CohortRepository cohorts;
    private final QuizQuestionRepository questions;
    private final QuizAttemptRepository attempts;
    private final StoredFileRepository storedFiles;
    private final FileService files;
    private final FileStorage storage;
    private final NotificationService notifications;
    private final CacheManager cacheManager;

    @Transactional
    public void update(Long lessonId, UpdateLessonRequest request, AuthenticatedUser user) {
        Lesson lesson = editable(lessonId, user);
        lesson.setTitle(request.title().strip());
        lesson.setContent(request.content());
        lesson.setDurationMinutes(request.durationMinutes());
        lessons.flush();
        chunks.deleteByLesson(lessonId);
        forget(lesson.getCourse().getId());
    }

    @Transactional
    public void delete(Long lessonId, AuthenticatedUser user) {
        Lesson lesson = editable(lessonId, user);
        Long courseId = lesson.getCourse().getId();
        if (lesson.getCourse().getStatus() == CourseStatus.PUBLISHED && lessons.countByCourseId(courseId) == 1) {
            throw new ApiException(HttpStatus.CONFLICT, "LAST_LESSON", "A published course needs at least one lesson");
        }
        List<StoredFile> owned = new ArrayList<>(lesson.getFiles());
        if (lesson.getVideoFile() != null) {
            owned.add(lesson.getVideoFile());
        }
        progress.deleteAllOf(lessonId);
        lessons.deleteLesson(lessonId);
        storedFiles.deleteAll(owned);
        storedFiles.flush();
        owned.forEach(file -> storage.delete(file.getStorageKey()));
        forget(courseId);
    }

    @Transactional
    public void reorder(Long courseId, List<Long> lessonIds, AuthenticatedUser user) {
        Course course = courses.findById(courseId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "COURSE_NOT_FOUND", "Course not found"));
        requireEditable(course, user);
        Set<Long> current = lessons.findByCourseIdOrderByOrderIndexAsc(courseId).stream().map(Lesson::getId)
                .collect(Collectors.toSet());
        if (lessonIds.size() != current.size() || !current.equals(new HashSet<>(lessonIds))) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_LESSON_ORDER",
                    "Send every lesson of the course once");
        }
        lessons.shiftOrder(courseId, PARKED);
        for (int i = 0; i < lessonIds.size(); i++) {
            lessons.setOrder(lessonIds.get(i), i + 1);
        }
        forget(courseId);
    }

    @Transactional
    public void setVideo(Long lessonId, VideoRequest request, AuthenticatedUser user) {
        Lesson lesson = editable(lessonId, user);
        StoredFile old = lesson.getVideoFile();
        StoredFile next = files.claim(request.fileId(), user.id());
        String youtubeId = null;
        String driveId = null;
        if (next != null) {
            if (!FileService.isVideo(next.getContentType())) {
                throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "NOT_A_VIDEO",
                        "Choose a video file, such as MP4");
            }
        } else if (StringUtils.hasText(request.link())) {
            Matcher youtube = YOUTUBE.matcher(request.link());
            Matcher drive = DRIVE.matcher(request.link());
            if (youtube.find()) {
                youtubeId = youtube.group(1);
            } else if (drive.find()) {
                driveId = drive.group(1);
            } else {
                throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_VIDEO_LINK",
                        "Paste a link to one YouTube or Google Drive video");
            }
        }
        lesson.setVideoFile(next);
        lesson.setYoutubeId(youtubeId);
        lesson.setDriveId(driveId);
        if (old != null && !old.equals(next)) {
            discard(old);
        }
        if (lesson.hasVideo()) {
            announce(lesson, "video");
        }
    }

    @Transactional
    public void addFiles(Long lessonId, List<Long> fileIds, AuthenticatedUser user) {
        Lesson lesson = editable(lessonId, user);
        fileIds.forEach(id -> lesson.getFiles().add(files.claim(id, user.id())));
        announce(lesson, "file");
    }

    @Transactional
    public void removeFile(Long lessonId, Long fileId, AuthenticatedUser user) {
        Lesson lesson = editable(lessonId, user);
        StoredFile file = lesson.getFiles().stream().filter(f -> f.getId().equals(fileId)).findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "FILE_NOT_FOUND", "File not found"));
        lesson.getFiles().remove(file);
        discard(file);
    }

    @Transactional
    public void addQuestion(Long lessonId, QuizQuestionRequest request, AuthenticatedUser user) {
        Lesson lesson = editable(lessonId, user);
        questions.save(QuizQuestion.builder().lesson(lesson).question(request.question().strip())
                .options(request.options().stream().map(o -> o.strip().replaceAll("\\s+", " ")).toList())
                .answerIndex(request.answerIndex()).build());
        attempts.deleteAllOf(lessonId);
    }

    @Transactional
    public void removeQuestion(Long questionId, AuthenticatedUser user) {
        QuizQuestion question = questions.findById(questionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "QUESTION_NOT_FOUND",
                        "Question not found"));
        editable(question.getLesson().getId(), user);
        questions.delete(question);
        attempts.deleteAllOf(question.getLesson().getId());
    }

    private Lesson editable(Long lessonId, AuthenticatedUser user) {
        Lesson lesson = access.managed(lessonId, user);
        requireEditable(lesson.getCourse(), user);
        return lesson;
    }

    private static void requireEditable(Course course, AuthenticatedUser user) {
        if (!user.canManageCourseOf(course.getInstructor().getId())) {
            throw new AccessDeniedException("Not the instructor of course " + course.getId());
        }
        if (course.getStatus() == CourseStatus.ARCHIVED) {
            throw new ApiException(HttpStatus.CONFLICT, "COURSE_ARCHIVED", "An archived course cannot be changed");
        }
    }

    private void discard(StoredFile file) {
        lessons.flush();
        storedFiles.delete(file);
        storedFiles.flush();
        storage.delete(file.getStorageKey());
    }

    private void announce(Lesson lesson, String what) {
        cohorts.findByCourseIdAndStatusInOrderByStartDateAsc(lesson.getCourse().getId(),
                        List.of(CohortStatus.IN_PROGRESS))
                .forEach(cohort -> notifications.sendToGroup(cohort.getId(), NotificationType.NEWS, "New " + what
                                + " in " + lesson.getCourse().getTitle() + ": " + lesson.getTitle() + ".",
                        "/lessons/" + lesson.getId()));
    }

    private void forget(Long courseId) {
        var cache = cacheManager.getCache(CacheConfig.COURSES);
        if (cache != null) {
            cache.evict(courseId);
        }
    }
}
