package com.route.lms.schedule.dto;

import com.route.lms.schedule.entity.LiveClass;

import java.time.LocalDateTime;

public record LiveClassResponse(Long id, Long cohortId, String courseTitle, String title, LocalDateTime startsAt,
                                String url) {

    public static LiveClassResponse from(LiveClass live) {
        return new LiveClassResponse(live.getId(), live.getCohort().getId(), live.getCohort().getCourse().getTitle(),
                live.getTitle(), live.getStartsAt(), live.getUrl());
    }
}
