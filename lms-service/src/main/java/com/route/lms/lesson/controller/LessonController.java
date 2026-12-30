package com.route.lms.lesson.controller;

import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.lesson.dto.AddFilesRequest;
import com.route.lms.lesson.dto.LessonOrderRequest;
import com.route.lms.lesson.dto.LessonPageResponse;
import com.route.lms.lesson.dto.NoteRequest;
import com.route.lms.lesson.dto.PostResponse;
import com.route.lms.lesson.dto.QuizAnswersRequest;
import com.route.lms.lesson.dto.QuizQuestionRequest;
import com.route.lms.lesson.dto.TextRequest;
import com.route.lms.lesson.dto.UpdateLessonRequest;
import com.route.lms.lesson.dto.VideoRequest;
import com.route.lms.lesson.service.LessonEditor;
import com.route.lms.lesson.service.LessonPageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class LessonController {

    private static final String INSTRUCTOR_OR_ADMIN = "hasAnyRole('INSTRUCTOR', 'ADMIN')";

    private final LessonPageService pages;
    private final LessonEditor editor;

    @GetMapping("/lessons/{id}")
    public LessonPageResponse page(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return pages.page(id, user);
    }

    @PostMapping("/lessons/{id}/quiz-attempts")
    @PreAuthorize("hasRole('STUDENT')")
    public LessonPageResponse.QuizResult answer(@PathVariable Long id, @Valid @RequestBody QuizAnswersRequest request,
                                                @AuthenticationPrincipal AuthenticatedUser user) {
        return pages.answerQuiz(id, request.answers(), user);
    }

    @PutMapping("/lessons/{id}/note")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void note(@PathVariable Long id, @Valid @RequestBody NoteRequest request,
                     @AuthenticationPrincipal AuthenticatedUser user) {
        pages.saveNote(id, request.content(), user);
    }

    @GetMapping("/lessons/{id}/posts")
    public List<PostResponse> posts(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return pages.posts(id, user);
    }

    @PostMapping("/lessons/{id}/posts")
    @ResponseStatus(HttpStatus.CREATED)
    public PostResponse ask(@PathVariable Long id, @Valid @RequestBody TextRequest request,
                            @AuthenticationPrincipal AuthenticatedUser user) {
        return pages.ask(id, request.content(), user);
    }

    @PostMapping("/posts/{id}/replies")
    @ResponseStatus(HttpStatus.CREATED)
    public PostResponse reply(@PathVariable Long id, @Valid @RequestBody TextRequest request,
                              @AuthenticationPrincipal AuthenticatedUser user) {
        return pages.reply(id, request.content(), user);
    }

    @PutMapping("/lessons/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(INSTRUCTOR_OR_ADMIN)
    public void update(@PathVariable Long id, @Valid @RequestBody UpdateLessonRequest request,
                       @AuthenticationPrincipal AuthenticatedUser user) {
        editor.update(id, request, user);
    }

    @DeleteMapping("/lessons/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(INSTRUCTOR_OR_ADMIN)
    public void delete(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        editor.delete(id, user);
    }

    @PutMapping("/courses/{id}/lesson-order")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(INSTRUCTOR_OR_ADMIN)
    public void reorder(@PathVariable Long id, @Valid @RequestBody LessonOrderRequest request,
                        @AuthenticationPrincipal AuthenticatedUser user) {
        editor.reorder(id, request.lessonIds(), user);
    }

    @PutMapping("/lessons/{id}/video")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(INSTRUCTOR_OR_ADMIN)
    public void video(@PathVariable Long id, @Valid @RequestBody VideoRequest request,
                      @AuthenticationPrincipal AuthenticatedUser user) {
        editor.setVideo(id, request, user);
    }

    @PostMapping("/lessons/{id}/files")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(INSTRUCTOR_OR_ADMIN)
    public void addFiles(@PathVariable Long id, @Valid @RequestBody AddFilesRequest request,
                         @AuthenticationPrincipal AuthenticatedUser user) {
        editor.addFiles(id, request.fileIds(), user);
    }

    @DeleteMapping("/lessons/{id}/files/{fileId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(INSTRUCTOR_OR_ADMIN)
    public void removeFile(@PathVariable Long id, @PathVariable Long fileId,
                           @AuthenticationPrincipal AuthenticatedUser user) {
        editor.removeFile(id, fileId, user);
    }

    @PostMapping("/lessons/{id}/quiz-questions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(INSTRUCTOR_OR_ADMIN)
    public void addQuestion(@PathVariable Long id, @Valid @RequestBody QuizQuestionRequest request,
                            @AuthenticationPrincipal AuthenticatedUser user) {
        editor.addQuestion(id, request, user);
    }

    @DeleteMapping("/quiz-questions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(INSTRUCTOR_OR_ADMIN)
    public void removeQuestion(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        editor.removeQuestion(id, user);
    }
}
