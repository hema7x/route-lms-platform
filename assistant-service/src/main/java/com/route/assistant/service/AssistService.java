package com.route.assistant.service;

import com.route.assistant.dto.AssistRequest;
import com.route.assistant.dto.AssistResponse;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class AssistService {

    private final ChatClient chatClient;
    private final PromptFactory prompts;

    public AssistService(ChatClient.Builder builder, PromptFactory prompts) {
        this.chatClient = builder.build();
        this.prompts = prompts;
    }

    public AssistResponse assist(AssistRequest request) {
        String text;
        try {
            text = chatClient.prompt().messages(prompts.create(request)).call().content();
        } catch (RuntimeException e) {
            throw new ModelUnavailableException("The AI model call failed", e);
        }
        if (!StringUtils.hasText(text)) {
            throw new ModelUnavailableException("The AI model returned no text", null);
        }
        return new AssistResponse(text.strip());
    }
}
