package com.route.lms.user.service;

import com.route.lms.common.dto.PageResponse;
import com.route.lms.common.error.ApiException;
import com.route.lms.notification.entity.NotificationType;
import com.route.lms.notification.service.NotificationService;
import com.route.lms.user.dto.UserResponse;
import com.route.lms.user.dto.UserSearch;
import com.route.lms.user.entity.AccountStatus;
import com.route.lms.user.entity.User;
import com.route.lms.user.repository.RefreshTokenRepository;
import com.route.lms.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AccountAdminService {

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final NotificationService notifications;

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> search(UserSearch search) {
        String pattern = StringUtils.hasText(search.q())
                ? "%" + search.q().strip().toLowerCase(Locale.ROOT).replaceAll("([\\\\%_])", "\\\\$1") + "%" : null;
        Specification<User> filter = (user, query, cb) -> cb.conjunction();
        if (search.role() != null) {
            filter = filter.and((user, query, cb) -> cb.equal(user.get("role"), search.role()));
        }
        if (search.status() == null) {
            filter = filter.and((user, query, cb) -> cb.notEqual(user.get("status"), AccountStatus.PENDING));
        } else {
            filter = filter.and((user, query, cb) -> cb.equal(user.get("status"), search.status()));
        }
        if (pattern != null) {
            filter = filter.and((user, query, cb) -> cb.or(cb.like(cb.lower(user.get("fullName")), pattern, '\\'),
                    cb.like(user.get("email"), pattern, '\\')));
        }
        return PageResponse.from(users.findAll(filter,
                        PageRequest.of(search.page(), search.size(), Sort.by("fullName", "id")))
                .map(UserResponse::from));
    }

    @Transactional
    public UserResponse changeStatus(Long id, AccountStatus next, Long adminId) {
        User user = find(id);
        if (id.equals(adminId)) {
            throw new ApiException(HttpStatus.CONFLICT, "OWN_ACCOUNT", "You cannot change your own account status");
        }
        if (next == AccountStatus.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATUS_CHANGE",
                    "An account cannot go back to waiting for approval");
        }
        boolean approved = user.getStatus() == AccountStatus.PENDING && next == AccountStatus.ACTIVE;
        user.setStatus(next);
        if (approved) {
            notifications.send(user, NotificationType.NEWS,
                    "Your instructor account is approved. Create your first course.", "/home");
        }
        users.flush();
        if (next == AccountStatus.SUSPENDED) {
            refreshTokens.revokeAllOf(id);
        }
        return UserResponse.from(user);
    }

    @Transactional
    public void decline(Long id) {
        User user = find(id);
        if (user.getStatus() != AccountStatus.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT, "NOT_PENDING", "This account is not waiting for approval");
        }
        refreshTokens.deleteAllOf(id);
        users.delete(user);
    }

    private User find(Long id) {
        return users.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "User not found"));
    }
}
