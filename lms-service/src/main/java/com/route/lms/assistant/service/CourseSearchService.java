package com.route.lms.assistant.service;

import com.route.lms.assistant.client.AssistantClient;
import com.route.lms.assistant.client.Embeddings;
import com.route.lms.assistant.dao.LessonChunk;
import com.route.lms.assistant.dao.LessonChunkDao;
import com.route.lms.assistant.dao.LessonChunkDao.LessonText;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds the parts of a course that are closest in meaning to a question. A lesson is split and embedded at the first
 * question after it was added, or after the embedding model changed. Lessons never change, so once is enough.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CourseSearchService {

    static final int CHUNK_LENGTH = 1000;
    static final int CHUNKS_IN_PROMPT = 5;
    private static final int TEXTS_PER_REQUEST = 100;

    private final LessonChunkDao dao;
    private final AssistantClient assistant;

    /** Has no transaction, so no database connection waits for the AI. */
    public List<LessonChunk> search(Long courseId, String question) {
        Embeddings embedded = assistant.embed(List.of(question));
        indexNewLessons(courseId, embedded.model());
        return dao.findClosest(courseId, embedded.model(), embedded.vectors().getFirst(), CHUNKS_IN_PROMPT);
    }

    private void indexNewLessons(Long courseId, String model) {
        List<LessonChunk> chunks = new ArrayList<>();
        for (LessonText lesson : dao.findUnindexedLessons(courseId, model)) {
            List<String> parts = TextChunker.split(lesson.content(), CHUNK_LENGTH);
            for (int i = 0; i < parts.size(); i++) {
                chunks.add(new LessonChunk(lesson.id(), lesson.title(), i, parts.get(i)));
            }
        }
        if (chunks.isEmpty()) {
            return;
        }
        // The title tells what a chunk from the middle of a lesson is about.
        List<String> texts = chunks.stream().map(chunk -> chunk.lessonTitle() + "\n" + chunk.content()).toList();
        List<float[]> vectors = new ArrayList<>();
        for (int from = 0; from < texts.size(); from += TEXTS_PER_REQUEST) {
            vectors.addAll(assistant.embed(texts.subList(from, Math.min(from + TEXTS_PER_REQUEST, texts.size())))
                    .vectors());
        }
        try {
            dao.saveAll(chunks, model, vectors);
            log.info("Indexed {} chunks of course {} with {}", chunks.size(), courseId, model);
        } catch (DuplicateKeyException e) {
            log.debug("Another question indexed course {} at the same time", courseId);
        }
    }
}
