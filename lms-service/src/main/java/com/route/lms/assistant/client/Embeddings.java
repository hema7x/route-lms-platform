package com.route.lms.assistant.client;

import java.util.List;

/** One vector for each text. Only vectors of the same model can be compared. */
public record Embeddings(String model, List<float[]> vectors) {
}
