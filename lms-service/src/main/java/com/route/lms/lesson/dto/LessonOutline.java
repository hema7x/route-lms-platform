package com.route.lms.lesson.dto;

public record LessonOutline(Long id, String title, int minutes, boolean video, int files, int questions,
                            boolean done) {
}
