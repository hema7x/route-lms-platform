package com.route.assistant.dto;

import java.util.List;

/** One vector for each text, in the same order. Only vectors of the same model can be compared. */
public record EmbedResponse(String model, List<float[]> vectors) {
}
