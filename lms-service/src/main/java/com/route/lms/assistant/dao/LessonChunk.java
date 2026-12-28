package com.route.lms.assistant.dao;

/** A part of a lesson, short enough to be about one thing. */
public record LessonChunk(Long lessonId, String lessonTitle, int index, String content) {
}
