package com.route.lms.assistant.client;

import java.util.List;

public record Embeddings(String model, List<float[]> vectors) {
}
