package com.route.assistant.service;

import com.route.assistant.dto.EmbedRequest;
import com.route.assistant.dto.EmbedResponse;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.stereotype.Service;

/** Turns texts into vectors. Texts with a similar meaning get vectors that are close to each other. */
@Service
public class EmbedService {

    private final EmbeddingModel model;

    public EmbedService(EmbeddingModel model) {
        this.model = model;
    }

    public EmbedResponse embed(EmbedRequest request) {
        EmbeddingResponse response;
        try {
            response = model.embedForResponse(request.texts());
        } catch (RuntimeException e) {
            throw new ModelUnavailableException("The embedding model call failed", e);
        }
        if (response.getResults().size() != request.texts().size()) {
            throw new ModelUnavailableException("The embedding model returned " + response.getResults().size()
                    + " vectors for " + request.texts().size() + " texts", null);
        }
        return new EmbedResponse(response.getMetadata().getModel(),
                response.getResults().stream().map(Embedding::getOutput).toList());
    }
}
