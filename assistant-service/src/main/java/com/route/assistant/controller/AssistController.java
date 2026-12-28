package com.route.assistant.controller;

import com.route.assistant.dto.AssistRequest;
import com.route.assistant.dto.AssistResponse;
import com.route.assistant.service.AssistService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AssistController {

    private final AssistService assistService;

    public AssistController(AssistService assistService) {
        this.assistService = assistService;
    }

    @PostMapping("/internal/assist")
    public AssistResponse assist(@Valid @RequestBody AssistRequest request) {
        return assistService.assist(request);
    }
}
