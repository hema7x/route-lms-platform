package com.route.lms.assistant.dao;

import lombok.RequiredArgsConstructor;
import oracle.jdbc.OracleTypes;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.SqlParameterValue;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/** Plain JDBC, because the search uses the AI Vector Search functions of Oracle. */
@Repository
@RequiredArgsConstructor
public class LessonChunkDao {

    private static final String UNINDEXED_LESSONS = """
            SELECT l.id, l.title, l.content
            FROM lessons l
            WHERE l.course_id = ?
              AND NOT EXISTS (SELECT 1 FROM lesson_chunks c WHERE c.lesson_id = l.id AND c.model = ?)
            ORDER BY l.order_index""";

    private static final String INSERT = """
            INSERT INTO lesson_chunks (lesson_id, model, chunk_index, content, embedding) VALUES (?, ?, ?, ?, ?)""";

    // Exact search. It compares only the chunks of one course, so it needs no vector index.
    private static final String CLOSEST = """
            SELECT l.id, l.title, c.chunk_index, c.content
            FROM lesson_chunks c
            JOIN lessons l ON l.id = c.lesson_id
            WHERE l.course_id = ? AND c.model = ?
            ORDER BY VECTOR_DISTANCE(c.embedding, ?, COSINE), c.id
            FETCH FIRST ? ROWS ONLY""";

    private final JdbcTemplate jdbc;

    public record LessonText(Long id, String title, String content) {
    }

    public List<LessonText> findUnindexedLessons(Long courseId, String model) {
        return jdbc.query(UNINDEXED_LESSONS, (rs, row) ->
                new LessonText(rs.getLong("id"), rs.getString("title"), rs.getString("content")), courseId, model);
    }

    /** All or nothing, so a lesson is never left with only some of its chunks. */
    @Transactional
    public void saveAll(List<LessonChunk> chunks, String model, List<float[]> embeddings) {
        List<Object[]> rows = new ArrayList<>();
        for (int i = 0; i < chunks.size(); i++) {
            LessonChunk chunk = chunks.get(i);
            rows.add(new Object[]{chunk.lessonId(), model, chunk.index(), chunk.content(), vector(embeddings.get(i))});
        }
        jdbc.batchUpdate(INSERT, rows);
    }

    public List<LessonChunk> findClosest(Long courseId, String model, float[] embedding, int limit) {
        return jdbc.query(CLOSEST, (rs, row) -> new LessonChunk(rs.getLong("id"), rs.getString("title"),
                rs.getInt("chunk_index"), rs.getString("content")), courseId, model, vector(embedding), limit);
    }

    private static SqlParameterValue vector(float[] values) {
        return new SqlParameterValue(OracleTypes.VECTOR_FLOAT32, values);
    }
}
