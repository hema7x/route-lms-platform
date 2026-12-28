package com.route.lms.assistant.service;

import com.route.lms.assignment.entity.Assignment;
import com.route.lms.assignment.entity.Submission;
import com.route.lms.assignment.entity.SubmissionStatus;
import com.route.lms.assignment.repository.AssignmentRepository;
import com.route.lms.assignment.repository.SubmissionRepository;
import com.route.lms.assistant.client.AssistantClient;
import com.route.lms.assistant.dto.DraftSummaryResponse;
import com.route.lms.common.config.AssistantProperties;
import com.route.lms.common.error.ApiException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;

@Slf4j
@Service
public class FeedbackDraftService {

    private final AssignmentRepository assignments;
    private final SubmissionRepository submissions;
    private final AssistantClient assistant;
    /** Shared by all requests, so two instructors together still make at most this many calls at once. */
    private final Semaphore slots;

    public FeedbackDraftService(AssignmentRepository assignments, SubmissionRepository submissions,
                                AssistantClient assistant, AssistantProperties properties) {
        this.assignments = assignments;
        this.submissions = submissions;
        this.assistant = assistant;
        this.slots = new Semaphore(properties.parallelDrafts());
    }

    /** Has no transaction: each draft is saved by itself, so one failure does not undo the others. */
    public DraftSummaryResponse draftAll(Long assignmentId, Long instructorId) {
        Assignment assignment = assignments.findWithCourseById(assignmentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ASSIGNMENT_NOT_FOUND",
                        "Assignment not found"));
        if (!assignment.getCohort().getCourse().getInstructor().getId().equals(instructorId)) {
            throw new AccessDeniedException("Not the instructor of assignment " + assignmentId);
        }
        List<Submission> ungraded = submissions.findByAssignmentIdAndStatus(assignmentId, SubmissionStatus.SUBMITTED);

        int succeeded = 0;
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Map<Long, Future<String>> drafts = new LinkedHashMap<>();
            ungraded.forEach(submission -> drafts.put(submission.getId(),
                    executor.submit(() -> draft(assignment, submission))));
            for (Map.Entry<Long, Future<String>> draft : drafts.entrySet()) {
                try {
                    submissions.saveAiFeedbackDraft(draft.getKey(), draft.getValue().get());
                    succeeded++;
                } catch (ExecutionException e) {
                    log.warn("No draft for submission {}: {}", draft.getKey(), e.getCause().getMessage());
                } catch (InterruptedException e) {
                    executor.shutdownNow();
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        return new DraftSummaryResponse(ungraded.size(), succeeded, ungraded.size() - succeeded);
    }

    /** Waiting for a free slot does not count towards the timeout of the call. */
    private String draft(Assignment assignment, Submission submission) throws InterruptedException {
        slots.acquire();
        try {
            return assistant.draftFeedback(assignment.getDescription(), assignment.getMaxScore(),
                    submission.getContent());
        } finally {
            slots.release();
        }
    }
}
