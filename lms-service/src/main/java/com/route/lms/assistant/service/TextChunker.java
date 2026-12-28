package com.route.lms.assistant.service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Splits a text into parts of whole sentences. Only a sentence longer than the limit is cut. */
final class TextChunker {

    /** java.text.BreakIterator does not know the Arabic question mark. */
    private static final Pattern SENTENCE_END = Pattern.compile("[.!?؟]\\s+|\\n+");

    private TextChunker() {
    }

    static List<String> split(String text, int maxLength) {
        List<String> chunks = new ArrayList<>();
        Matcher sentences = SENTENCE_END.matcher(text);
        int start = 0;
        int end = 0;
        while (end < text.length()) {
            int next = sentences.find() ? sentences.end() : text.length();
            if (next - start > maxLength) {
                add(chunks, text.substring(start, end));
                start = end;
                while (next - start > maxLength) {
                    int cut = start + maxLength;
                    if (Character.isHighSurrogate(text.charAt(cut - 1))) {
                        cut--;
                    }
                    add(chunks, text.substring(start, cut));
                    start = cut;
                }
            }
            end = next;
        }
        add(chunks, text.substring(start));
        return chunks;
    }

    private static void add(List<String> chunks, String chunk) {
        if (!chunk.isBlank()) {
            chunks.add(chunk.strip());
        }
    }
}
