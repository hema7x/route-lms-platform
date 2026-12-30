package com.route.lms.user.controller;

import com.route.lms.common.dto.PageResponse;
import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.user.dto.AccountStatusRequest;
import com.route.lms.user.dto.CreateUserRequest;
import com.route.lms.user.dto.UserResponse;
import com.route.lms.user.dto.UserSearch;
import com.route.lms.user.entity.Role;
import com.route.lms.user.service.AccountAdminService;
import com.route.lms.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/users")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final UserService userService;
    private final AccountAdminService accountAdminService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse createInstructor(@Valid @RequestBody CreateUserRequest request) {
        return userService.create(request, Role.INSTRUCTOR);
    }

    @GetMapping
    public PageResponse<UserResponse> search(@Valid @ParameterObject UserSearch search) {
        return accountAdminService.search(search);
    }

    @PatchMapping("/{id}/status")
    public UserResponse changeStatus(@PathVariable Long id, @Valid @RequestBody AccountStatusRequest request,
                                     @AuthenticationPrincipal AuthenticatedUser user) {
        return accountAdminService.changeStatus(id, request.status(), user.id());
    }

    @DeleteMapping("/{id}/application")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void decline(@PathVariable Long id) {
        accountAdminService.decline(id);
    }
}
