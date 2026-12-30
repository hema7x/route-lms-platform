package com.route.lms.chat.service;

import com.route.lms.chat.dto.ChatResponse;
import com.route.lms.chat.dto.SendMessageRequest;
import com.route.lms.chat.dto.SharedFileResponse;
import com.route.lms.chat.entity.ChatMessage;
import com.route.lms.chat.entity.ChatReaction;
import com.route.lms.chat.entity.ChatRead;
import com.route.lms.chat.repository.ChatMessageRepository;
import com.route.lms.chat.repository.ChatReactionRepository;
import com.route.lms.chat.repository.ChatReadRepository;
import com.route.lms.cohort.entity.Cohort;
import com.route.lms.cohort.repository.CohortRepository;
import com.route.lms.cohort.service.CohortAccess;
import com.route.lms.common.error.ApiException;
import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.enrollment.entity.Enrollment;
import com.route.lms.enrollment.repository.EnrollmentRepository;
import com.route.lms.file.service.FileLinks;
import com.route.lms.file.service.FileService;
import com.route.lms.notification.entity.NotificationType;
import com.route.lms.notification.service.NotificationService;
import com.route.lms.user.dto.PersonResponse;
import com.route.lms.user.entity.User;
import com.route.lms.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class ChatService {

    private static final int HISTORY = 200;

    private final ChatMessageRepository messages;
    private final ChatReactionRepository reactions;
    private final ChatReadRepository reads;
    private final CohortRepository cohorts;
    private final EnrollmentRepository enrollments;
    private final CohortAccess access;
    private final UserRepository users;
    private final FileService files;
    private final FileLinks links;
    private final NotificationService notifications;

    @Transactional(readOnly = true)
    public ChatResponse history(Long cohortId, AuthenticatedUser user) {
        access.member(cohortId, user);
        List<ChatMessage> list = messages.findByCohortIdOrderByIdDesc(cohortId, Limit.of(HISTORY)).reversed();
        Map<Long, List<ChatReaction>> byMessage = list.isEmpty() ? Map.of() : reactions
                .findByMessageIdInOrderByIdAsc(list.stream().map(ChatMessage::getId).toList()).stream()
                .collect(Collectors.groupingBy(r -> r.getMessage().getId()));
        return new ChatResponse(
                reads.findByCohortIdAndUserId(cohortId, user.id()).map(ChatRead::getLastMessageId).orElse(0L),
                list.stream().map(m -> response(m, byMessage.getOrDefault(m.getId(), List.of()), user.id())).toList());
    }

    @Transactional
    public ChatResponse.Message send(Long cohortId, SendMessageRequest request, AuthenticatedUser user) {
        Cohort cohort = access.member(cohortId, user);
        ChatMessage replyTo = request.replyToId() == null ? null
                : messages.findByIdAndCohortId(request.replyToId(), cohortId).orElse(null);
        ChatMessage message = messages.save(ChatMessage.builder().cohort(cohort)
                .author(users.findById(user.id()).orElseThrow())
                .content(StringUtils.hasText(request.content()) ? request.content().strip() : null)
                .file(files.claim(request.fileId(), user.id())).replyTo(replyTo).build());
        markRead(cohort, message.getId(), user.id());
        String text = "New messages in " + cohort.getCourse().getTitle() + ", " + cohort.getName() + ".";
        User instructor = cohort.getCourse().getInstructor();
        Stream.concat(Stream.of(instructor),
                        enrollments.findMembers(cohortId).stream().map(Enrollment::getStudent))
                .filter(person -> !person.getId().equals(user.id()))
                .forEach(person -> notifications.send(person, NotificationType.CHAT, text, "/groups/" + cohortId));
        return response(message, List.of(), user.id());
    }

    @Transactional
    public void delete(Long messageId, AuthenticatedUser user) {
        ChatMessage message = find(messageId);
        access.member(message.getCohort().getId(), user);
        if (!message.getAuthor().getId().equals(user.id())
                && !user.canManageCourseOf(message.getCohort().getCourse().getInstructor().getId())) {
            throw new AccessDeniedException("Not the author of message " + messageId);
        }
        messages.delete(message);
    }

    @Transactional
    public void react(Long messageId, int emoji, AuthenticatedUser user) {
        ChatMessage message = find(messageId);
        access.member(message.getCohort().getId(), user);
        reactions.findByMessageIdAndUserIdAndEmoji(messageId, user.id(), emoji)
                .ifPresentOrElse(reactions::delete, () -> reactions.save(ChatReaction.builder().message(message)
                        .user(users.getReferenceById(user.id())).emoji(emoji).build()));
    }

    @Transactional
    public void seen(Long cohortId, AuthenticatedUser user) {
        Cohort cohort = access.member(cohortId, user);
        Long last = messages.findLastId(cohortId);
        if (last != null) {
            markRead(cohort, last, user.id());
        }
    }

    @Transactional(readOnly = true)
    public List<SharedFileResponse> sharedFiles(Long cohortId, AuthenticatedUser user) {
        access.member(cohortId, user);
        return messages.findByCohortIdAndFileIsNotNullOrderByIdDesc(cohortId).stream()
                .map(m -> new SharedFileResponse(links.link(m.getFile()), m.getAuthor().getFullName(),
                        m.getCreatedAt())).toList();
    }

    @Transactional(readOnly = true)
    public long unreadGroups(AuthenticatedUser user) {
        List<Long> ids = switch (user.role()) {
            case STUDENT -> enrollments.findOpenCohortIds(user.id());
            case INSTRUCTOR -> cohorts.findTaughtBy(user.id()).stream().map(Cohort::getId).toList();
            case ADMIN -> List.of();
        };
        return ids.isEmpty() ? 0 : messages.countUnread(ids, user.id()).size();
    }

    private void markRead(Cohort cohort, Long messageId, Long userId) {
        ChatRead read = reads.findByCohortIdAndUserId(cohort.getId(), userId)
                .orElseGet(() -> ChatRead.builder().cohort(cohort).user(users.getReferenceById(userId))
                        .lastMessageId(0L).build());
        if (read.getLastMessageId() < messageId) {
            read.setLastMessageId(messageId);
            reads.save(read);
        }
    }

    private ChatMessage find(Long messageId) {
        return messages.findWithCohortById(messageId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "MESSAGE_NOT_FOUND", "Message not found"));
    }

    private ChatResponse.Message response(ChatMessage message, List<ChatReaction> list, Long userId) {
        ChatMessage quoted = message.getReplyTo();
        Map<Integer, List<ChatReaction>> byEmoji = list.stream()
                .collect(Collectors.groupingBy(ChatReaction::getEmoji, TreeMap::new, Collectors.toList()));
        return new ChatResponse.Message(message.getId(), PersonResponse.from(message.getAuthor()),
                message.getContent(), links.link(message.getFile()),
                quoted == null ? null : new ChatResponse.Quote(quoted.getId(), quoted.getAuthor().getId(),
                        quoted.getAuthor().getFullName(), quoted.preview()),
                byEmoji.entrySet().stream().map(e -> new ChatResponse.Reaction(e.getKey(),
                        e.getValue().stream().anyMatch(r -> r.getUser().getId().equals(userId)),
                        e.getValue().stream().map(r -> r.getUser().getFullName()).toList())).toList(),
                message.getCreatedAt());
    }
}
