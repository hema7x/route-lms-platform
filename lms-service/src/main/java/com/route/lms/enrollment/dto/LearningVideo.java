package com.route.lms.enrollment.dto;

public record LearningVideo(Long lessonId, String title, int minutes, Long courseId, String courseTitle, String art,
                            String youtubeId, String driveId, boolean done) {
}
