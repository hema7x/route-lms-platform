package com.route.assistant.dto;

import java.util.List;

public record EmbedResponse(String model, List<float[]> vectors) {
}
