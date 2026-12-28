package com.route.lms.assistant.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TextChunkerTests {

    @Test
    void keepsAShortTextWhole() {
        assertThat(TextChunker.split(" One. Two. ", 100)).containsExactly("One. Two.");
    }

    @Test
    void breaksBetweenSentences() {
        assertThat(TextChunker.split("One is here. Two is here. Three is here.", 27))
                .containsExactly("One is here. Two is here.", "Three is here.");
        assertThat(TextChunker.split("ما هو الصنف؟ الصنف قالب.", 15)).containsExactly("ما هو الصنف؟", "الصنف قالب.");
    }

    @Test
    void cutsOnlyASentenceThatIsTooLongAndLosesNothing() {
        List<String> chunks = TextChunker.split("Hi. " + "x".repeat(25) + ". End.", 10);
        assertThat(chunks).allMatch(chunk -> chunk.length() <= 10);
        assertThat(String.join("", chunks).replace(" ", "")).isEqualTo("Hi." + "x".repeat(25) + ".End.");
    }

    @Test
    void neverCutsAnEmojiInHalf() {
        assertThat(TextChunker.split("😀".repeat(10), 5)).containsOnly("😀😀");
    }
}
