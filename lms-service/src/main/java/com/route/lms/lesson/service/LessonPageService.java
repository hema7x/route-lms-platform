package com.route.lms.lesson.service;

import com.route.lms.cohort.entity.CohortStatus;
import com.route.lms.common.error.ApiException;
import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.course.entity.Course;
import com.route.lms.course.entity.CourseArt;
import com.route.lms.course.entity.Lesson;
import com.route.lms.enrollment.entity.Enrollment;
import com.route.lms.enrollment.entity.EnrollmentStatus;
import com.route.lms.file.entity.StoredFile;
import com.route.lms.file.service.FileLinks;
import com.route.lms.lesson.dto.LessonPageResponse;
import com.route.lms.lesson.dto.PostResponse;
import com.route.lms.lesson.entity.LessonNote;
import com.route.lms.lesson.entity.LessonPost;
import com.route.lms.lesson.entity.QuizAttempt;
import com.route.lms.lesson.entity.QuizQuestion;
import com.route.lms.lesson.repository.LessonNoteRepository;
import com.route.lms.lesson.repository.LessonPostRepository;
import com.route.lms.lesson.repository.QuizAttemptRepository;
import com.route.lms.lesson.repository.QuizQuestionRepository;
import com.route.lms.notification.entity.NotificationType;
import com.route.lms.notification.service.NotificationService;
import com.route.lms.user.dto.PersonResponse;
import com.route.lms.user.entity.User;
import com.route.lms.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
public class LessonPageService {

    private final LessonAccess access;
    private final LessonOutlines outlines;
    private final QuizQuestionRepository questions;
    private final QuizAttemptRepository attempts;
    private final LessonNoteRepository notes;
    private final LessonPostRepository posts;
    private final UserRepository users;
    private final FileLinks links;
    private final NotificationService notifications;

    @Transactional(readOnly = true)
    public LessonPageResponse page(Long lessonId, AuthenticatedUser user) {
        Lesson lesson = access.readable(lessonId, user);
        Course course = lesson.getCourse();
        boolean manager = user.canManageCourseOf(course.getInstructor().getId());
        Enrollment enrollment = manager ? null : access.requireStudent(user.id(), course.getId());
        List<QuizQuestion> quiz = questions.findByLessonIdOrderByIdAsc(lessonId);
        return new LessonPageResponse(lessonId, course.getId(), course.getTitle(), CourseArt.of(course),
                lesson.getTitle(), lesson.getContent(), lesson.getDurationMinutes(), links.link(lesson.getVideoFile()),
                lesson.getYoutubeId(), lesson.getDriveId(),
                lesson.getFiles().stream().sorted(Comparator.comparing(StoredFile::getId)).map(links::link).toList(),
                quiz.stream().map(q -> new LessonPageResponse.Question(q.getId(), q.getQuestion(), q.getOptions(),
                        manager ? q.getAnswerIndex() : null)).toList(),
                attempts.findByLessonIdAndStudentId(lessonId, user.id()).map(a -> result(a, quiz)).orElse(null),
                notes.findByLessonIdAndUserId(lessonId, user.id()).map(LessonNote::getContent).orElse(null),
                posts.countByLessonIdAndParentIsNull(lessonId),
                enrollment == null ? null : enrollment.getId(), manager,
                enrollment != null && enrollment.getStatus() == EnrollmentStatus.ACTIVE
                        && enrollment.getCohort().getStatus() == CohortStatus.IN_PROGRESS,
                outlines.of(course.getId(), enrollment == null ? null : enrollment.getId()));
    }

    @Transactional
    public LessonPageResponse.QuizResult answerQuiz(Long lessonId, List<Integer> answers, AuthenticatedUser user) {
        Lesson lesson = access.readable(lessonId, user);
        List<QuizQuestion> quiz = questions.findByLessonIdOrderByIdAsc(lessonId);
        if (quiz.size() != answers.size()) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "QUIZ_CHANGED",
                    "Answer every question. Reload the page if the quiz changed");
        }
        int correct = (int) IntStream.range(0, quiz.size())
                .filter(i -> quiz.get(i).getAnswerIndex().equals(answers.get(i))).count();
        QuizAttempt attempt = attempts.findByLessonIdAndStudentId(lessonId, user.id())
                .orElseGet(() -> QuizAttempt.builder().lesson(lesson).student(users.getReferenceById(user.id()))
                        .build());
        attempt.setAnswers(answers.stream().map(String::valueOf).collect(Collectors.joining(",")));
        attempt.setCorrect(correct);
        return result(attempts.save(attempt), quiz);
    }

    @Transactional
    public void saveNote(Long lessonId, String content, AuthenticatedUser user) {
        Lesson lesson = access.readable(lessonId, user);
        LessonNote note = notes.findByLessonIdAndUserId(lessonId, user.id())
                .orElseGet(() -> LessonNote.builder().lesson(lesson).user(users.getReferenceById(user.id())).build());
        note.setContent(content);
        notes.save(note);
    }

    @Transactional(readOnly = true)
    public List<PostResponse> posts(Long lessonId, AuthenticatedUser user) {
        Long instructorId = access.readable(lessonId, user).getCourse().getInstructor().getId();
        List<LessonPost> all = posts.findByLessonIdOrderByIdAsc(lessonId);
        Map<Long, List<PostResponse>> replies = all.stream().filter(p -> p.getParent() != null)
                .collect(Collectors.groupingBy(p -> p.getParent().getId(),
                        Collectors.mapping(p -> response(p, instructorId, List.of()), Collectors.toList())));
        return all.stream().filter(p -> p.getParent() == null)
                .sorted(Comparator.comparing(LessonPost::getId).reversed())
                .map(p -> response(p, instructorId, replies.getOrDefault(p.getId(), List.of()))).toList();
    }

    @Transactional
    public PostResponse ask(Long lessonId, String content, AuthenticatedUser user) {
        Lesson lesson = access.readable(lessonId, user);
        User author = users.findById(user.id()).orElseThrow();
        User instructor = lesson.getCourse().getInstructor();
        LessonPost post = posts.save(LessonPost.builder().lesson(lesson).author(author).content(content.strip())
                .build());
        if (!author.getId().equals(instructor.getId())) {
            notifications.send(instructor, NotificationType.POST,
                    author.getFullName() + " asked a question in " + lesson.getTitle() + ".", link(lesson));
        }
        return response(post, instructor.getId(), List.of());
    }

    @Transactional
    public PostResponse reply(Long postId, String content, AuthenticatedUser user) {
        LessonPost question = posts.findById(postId).filter(p -> p.getParent() == null)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "POST_NOT_FOUND", "Question not found"));
        Lesson lesson = access.readable(question.getLesson().getId(), user);
        User author = users.findById(user.id()).orElseThrow();
        LessonPost reply = posts.save(LessonPost.builder().lesson(lesson).author(author).parent(question)
                .content(content.strip()).build());
        if (!question.getAuthor().getId().equals(user.id())) {
            notifications.send(question.getAuthor(), NotificationType.POST,
                    author.getFullName() + " replied to your question in " + lesson.getTitle() + ".", link(lesson));
        }
        return response(reply, lesson.getCourse().getInstructor().getId(), List.of());
    }

    private static LessonPageResponse.QuizResult result(QuizAttempt attempt, List<QuizQuestion> quiz) {
        List<Integer> answers = Arrays.stream(attempt.getAnswers().split(",")).map(Integer::valueOf).toList();
        if (answers.size() != quiz.size()) {
            return null;
        }
        return new LessonPageResponse.QuizResult(answers, IntStream.range(0, quiz.size())
                .mapToObj(i -> quiz.get(i).getAnswerIndex().equals(answers.get(i))).toList(), attempt.getCorrect());
    }

    private static PostResponse response(LessonPost post, Long instructorId, List<PostResponse> replies) {
        return new PostResponse(post.getId(), PersonResponse.from(post.getAuthor()),
                post.getAuthor().getId().equals(instructorId), post.getContent(), post.getCreatedAt(), replies);
    }

    private static String link(Lesson lesson) {
        return "/lessons/" + lesson.getId() + "?tab=questions";
    }
}
