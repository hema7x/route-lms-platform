package com.route.assistant.controller;

import com.route.assistant.dto.AssistRequest;
import com.route.assistant.dto.AssistResponse;
import com.route.assistant.dto.EmbedRequest;
import com.route.assistant.dto.EmbedResponse;
import com.route.assistant.service.AssistService;
import com.route.assistant.service.EmbedService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AssistController {

    private final AssistService assistService;
    private final EmbedService embedService;

    public AssistController(AssistService assistService, EmbedService embedService) {
        this.assistService = assistService;
        this.embedService = embedService;
    }

    @PostMapping("/internal/assist")
    public AssistResponse assist(@Valid @RequestBody AssistRequest request) {
        return assistService.assist(request);
    }

    @PostMapping("/internal/embed")
    public EmbedResponse embed(@Valid @RequestBody EmbedRequest request) {
        return embedService.embed(request);
    }
}
