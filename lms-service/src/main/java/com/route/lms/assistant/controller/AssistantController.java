package com.route.lms.assistant.controller;

import com.route.lms.assistant.dto.AskRequest;
import com.route.lms.assistant.dto.AskResponse;
import com.route.lms.assistant.dto.CourseAnswerResponse;
import com.route.lms.assistant.dto.DraftSummaryResponse;
import com.route.lms.assistant.service.FeedbackDraftService;
import com.route.lms.assistant.service.QuestionService;
import com.route.lms.common.security.AuthenticatedUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AssistantController {

    private final QuestionService questionService;
    private final FeedbackDraftService draftService;

    @PostMapping("/lessons/{id}/ask")
    @PreAuthorize("hasRole('STUDENT')")
    public AskResponse ask(@PathVariable Long id, @Valid @RequestBody AskRequest request,
                           @AuthenticationPrincipal AuthenticatedUser user) {
        return questionService.askLesson(id, request.question(), user.id());
    }

    @PostMapping("/courses/{id}/ask")
    @PreAuthorize("hasRole('STUDENT')")
    public CourseAnswerResponse askCourse(@PathVariable Long id, @Valid @RequestBody AskRequest request,
                                          @AuthenticationPrincipal AuthenticatedUser user) {
        return questionService.askCourse(id, request.question(), user.id());
    }

    @PostMapping("/assignments/{id}/ai-feedback")
    @PreAuthorize("hasRole('INSTRUCTOR')")
    public DraftSummaryResponse draftFeedback(@PathVariable Long id,
                                              @AuthenticationPrincipal AuthenticatedUser user) {
        return draftService.draftAll(id, user.id());
    }
}
