package com.route.lms.common.seed;

import com.route.lms.user.dto.CreateUserRequest;
import com.route.lms.user.entity.Role;
import com.route.lms.user.repository.UserRepository;
import com.route.lms.user.service.UserService;
import jakarta.annotation.PostConstruct;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.stream.Collectors;

@Slf4j
@Component
@Profile("prod")
public class FirstAdminCreator {

    private final UserRepository users;
    private final UserService userService;
    private final Validator validator;
    private final String email;
    private final String password;

    public FirstAdminCreator(UserRepository users, UserService userService, Validator validator,
                             @Value("${app.admin.email}") String email,
                             @Value("${app.admin.password}") String password) {
        this.users = users;
        this.userService = userService;
        this.validator = validator;
        this.email = email;
        this.password = password;
    }

    @PostConstruct
    void create() {
        if (users.existsByRole(Role.ADMIN)) {
            return;
        }
        CreateUserRequest admin = new CreateUserRequest("Route Admin", email, password, null);
        String problems = validator.validate(admin).stream()
                .map(violation -> violation.getPropertyPath() + " " + violation.getMessage())
                .sorted().collect(Collectors.joining(", "));
        if (!problems.isEmpty()) {
            throw new IllegalStateException(
                    "There is no admin yet. Correct LMS_ADMIN_EMAIL and LMS_ADMIN_PASSWORD: " + problems);
        }
        userService.create(admin, Role.ADMIN);
        log.info("The first admin was created");
    }
}
