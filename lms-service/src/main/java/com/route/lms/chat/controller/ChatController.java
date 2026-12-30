package com.route.lms.chat.controller;

import com.route.lms.chat.dto.ChatResponse;
import com.route.lms.chat.dto.SendMessageRequest;
import com.route.lms.chat.dto.SharedFileResponse;
import com.route.lms.chat.service.ChatService;
import com.route.lms.common.security.AuthenticatedUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @GetMapping("/cohorts/{id}/messages")
    public ChatResponse history(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return chatService.history(id, user);
    }

    @PostMapping("/cohorts/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public ChatResponse.Message send(@PathVariable Long id, @Valid @RequestBody SendMessageRequest request,
                                     @AuthenticationPrincipal AuthenticatedUser user) {
        return chatService.send(id, request, user);
    }

    @PostMapping("/cohorts/{id}/messages/seen")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void seen(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        chatService.seen(id, user);
    }

    @GetMapping("/cohorts/{id}/files")
    public List<SharedFileResponse> files(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return chatService.sharedFiles(id, user);
    }

    @DeleteMapping("/messages/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        chatService.delete(id, user);
    }

    @PostMapping("/messages/{id}/reactions/{emoji}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void react(@PathVariable Long id, @PathVariable @Min(0) @Max(3) int emoji,
                      @AuthenticationPrincipal AuthenticatedUser user) {
        chatService.react(id, emoji, user);
    }
}
