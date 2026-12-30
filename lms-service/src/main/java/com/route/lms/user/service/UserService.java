package com.route.lms.user.service;

import com.route.lms.common.error.ApiException;
import com.route.lms.common.validation.EgyptianMobile;
import com.route.lms.notification.entity.NotificationType;
import com.route.lms.notification.service.NotificationService;
import com.route.lms.user.dto.CreateUserRequest;
import com.route.lms.user.dto.RegisterRequest;
import com.route.lms.user.dto.UserResponse;
import com.route.lms.user.entity.AccountStatus;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import com.route.lms.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final NotificationService notifications;

    @Transactional
    public UserResponse create(CreateUserRequest request, Role role) {
        return UserResponse.from(insert(request, role, AccountStatus.ACTIVE, null));
    }

    @Transactional
    public UserResponse apply(RegisterRequest request) {
        User user = insert(request.account(), Role.INSTRUCTOR, AccountStatus.PENDING, request.bio());
        notifications.sendToAdmins(NotificationType.OTHER, user.getFullName() + " applied to teach.", "/people");
        return UserResponse.from(user);
    }

    private User insert(CreateUserRequest request, Role role, AccountStatus status, String bio) {
        String email = normalizeEmail(request.email());
        if (users.existsByEmail(email)) {
            throw emailTaken();
        }
        User user = User.builder()
                .fullName(request.fullName().strip())
                .email(email)
                .password(passwordEncoder.encode(request.password()))
                .phone(EgyptianMobile.Validator.normalize(request.phone()))
                .role(role)
                .status(status)
                .bio(bio)
                .build();
        try {
            return users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw emailTaken();
        }
    }

    @Transactional(readOnly = true)
    public UserResponse get(Long id) {
        return users.findById(id).map(UserResponse::from)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "User not found"));
    }

    public static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    static ApiException emailTaken() {
        return new ApiException(HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS", "This email is already registered");
    }
}
