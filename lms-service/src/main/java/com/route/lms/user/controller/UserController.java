package com.route.lms.user.controller;

import com.route.lms.common.security.AuthenticatedUser;
import com.route.lms.user.dto.ChangePasswordRequest;
import com.route.lms.user.dto.EmailPreferences;
import com.route.lms.user.dto.ProfileRequest;
import com.route.lms.user.dto.UserResponse;
import com.route.lms.user.service.ProfileService;
import com.route.lms.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final ProfileService profileService;

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal AuthenticatedUser user) {
        return userService.get(user.id());
    }

    @PutMapping("/me")
    public UserResponse update(@Valid @RequestBody ProfileRequest request,
                               @AuthenticationPrincipal AuthenticatedUser user) {
        return profileService.update(user.id(), request);
    }

    @PutMapping(path = "/me/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public UserResponse photo(@RequestParam MultipartFile file, @AuthenticationPrincipal AuthenticatedUser user) {
        return profileService.setPhoto(user.id(), file);
    }

    @PutMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void password(@Valid @RequestBody ChangePasswordRequest request,
                         @AuthenticationPrincipal AuthenticatedUser user) {
        profileService.changePassword(user.id(), request);
    }

    @PutMapping("/me/emails")
    public UserResponse emails(@Valid @RequestBody EmailPreferences request,
                               @AuthenticationPrincipal AuthenticatedUser user) {
        return profileService.setEmails(user.id(), request);
    }
}
