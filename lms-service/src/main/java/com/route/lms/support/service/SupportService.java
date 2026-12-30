package com.route.lms.support.service;

import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.service.CohortService;
import com.route.lms.common.error.ApiException;
import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.enrollment.entity.EnrollmentStatus;
import com.route.lms.enrollment.repository.EnrollmentRepository;
import com.route.lms.file.service.FileLinks;
import com.route.lms.file.service.FileService;
import com.route.lms.notification.entity.NotificationType;
import com.route.lms.notification.service.NotificationService;
import com.route.lms.support.dto.SupportRequest;
import com.route.lms.support.dto.SupportResponse;
import com.route.lms.support.entity.SupportReply;
import com.route.lms.support.entity.SupportReport;
import com.route.lms.support.repository.SupportReportRepository;
import com.route.lms.user.dto.PersonResponse;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import com.route.lms.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SupportService {

    private final SupportReportRepository reports;
    private final CohortService cohorts;
    private final EnrollmentRepository enrollments;
    private final UserRepository users;
    private final FileService files;
    private final FileLinks links;
    private final NotificationService notifications;

    @Transactional(readOnly = true)
    public List<SupportResponse> list(AuthenticatedUser user) {
        return visibleTo(user).stream().map(report -> response(report, user.id()))
                .sorted(Comparator.comparing((SupportResponse r) -> r.status() == SupportResponse.Status.SOLVED))
                .toList();
    }

    @Transactional(readOnly = true)
    public long countToAnswer(AuthenticatedUser user) {
        return user.role() == Role.STUDENT ? 0
                : visibleTo(user).stream().filter(report -> waitsForReply(report)).count();
    }

    @Transactional(readOnly = true)
    public SupportResponse one(Long id, AuthenticatedUser user) {
        return response(find(id, user), user.id());
    }

    @Transactional
    public SupportResponse send(SupportRequest request, AuthenticatedUser user) {
        Cohort cohort = null;
        if (request.cohortId() != null) {
            cohort = cohorts.get(request.cohortId());
            enrollments.findByStudentIdAndCohortId(user.id(), cohort.getId())
                    .filter(e -> e.getStatus() != EnrollmentStatus.WITHDRAWN)
                    .orElseThrow(() -> new AccessDeniedException("Not a member of the cohort"));
        }
        User author = users.findById(user.id()).orElseThrow();
        SupportReport report = reports.save(SupportReport.builder().author(author).cohort(cohort)
                .recipient(cohort == null ? null : cohort.getCourse().getInstructor()).type(request.type())
                .subject(request.subject().strip()).content(request.content())
                .file(files.claim(request.fileId(), user.id())).build());
        tellOtherSide(report, author, author.getFullName() + " sent a report: " + report.getSubject() + ".");
        return response(report, user.id());
    }

    @Transactional
    public SupportResponse reply(Long id, String content, AuthenticatedUser user) {
        SupportReport report = find(id, user);
        User author = users.findById(user.id()).orElseThrow();
        report.getReplies().add(SupportReply.builder().report(report).author(author).content(content.strip())
                .build());
        report.setSolved(false);
        reports.flush();
        tellOtherSide(report, author, author.getFullName() + " replied to the report: " + report.getSubject() + ".");
        return response(report, user.id());
    }

    @Transactional
    public SupportResponse solve(Long id, AuthenticatedUser user) {
        SupportReport report = find(id, user);
        report.setSolved(true);
        if (!report.getAuthor().getId().equals(user.id())) {
            notifications.send(report.getAuthor(), NotificationType.POST,
                    "Your report is solved: " + report.getSubject() + ".", "/reports/" + id);
        }
        return response(report, user.id());
    }

    private void tellOtherSide(SupportReport report, User sender, String text) {
        String link = "/reports/" + report.getId();
        if (!report.getAuthor().getId().equals(sender.getId())) {
            notifications.send(report.getAuthor(), NotificationType.POST, text, link);
        } else if (report.getRecipient() != null) {
            notifications.send(report.getRecipient(), NotificationType.POST, text, link);
        } else {
            notifications.sendToAdmins(NotificationType.POST, text, link);
        }
    }

    private List<SupportReport> visibleTo(AuthenticatedUser user) {
        return switch (user.role()) {
            case STUDENT -> reports.findByAuthorIdOrderByIdDesc(user.id());
            case INSTRUCTOR -> reports.findByRecipientIdOrderByIdDesc(user.id());
            case ADMIN -> reports.findByRecipientIsNullOrderByIdDesc();
        };
    }

    private SupportReport find(Long id, AuthenticatedUser user) {
        return reports.findById(id)
                .filter(r -> r.getAuthor().getId().equals(user.id())
                        || (r.getRecipient() == null ? user.role() == Role.ADMIN
                        : r.getRecipient().getId().equals(user.id())))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "REPORT_NOT_FOUND", "Report not found"));
    }

    private static boolean waitsForReply(SupportReport report) {
        return !report.isSolved() && (report.getReplies().isEmpty()
                || report.getReplies().getLast().getAuthor().getId().equals(report.getAuthor().getId()));
    }

    private SupportResponse response(SupportReport report, Long userId) {
        SupportResponse.Status status = report.isSolved() ? SupportResponse.Status.SOLVED
                : waitsForReply(report) ? SupportResponse.Status.WAITING : SupportResponse.Status.ANSWERED;
        return new SupportResponse(report.getId(), PersonResponse.from(report.getAuthor()),
                PersonResponse.from(report.getRecipient()),
                report.getCohort() == null ? null : report.getCohort().getCourse().getTitle(), report.getType(),
                report.getSubject(), report.getContent(), links.link(report.getFile()), status,
                status == SupportResponse.Status.WAITING && !report.getAuthor().getId().equals(userId),
                report.getCreatedAt(), report.getReplies().stream()
                .map(r -> new SupportResponse.Reply(r.getId(), PersonResponse.from(r.getAuthor()), r.getContent(),
                        r.getCreatedAt())).toList());
    }
}
