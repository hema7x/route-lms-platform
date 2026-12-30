package com.route.lms.schedule.dto;

import com.route.lms.schedule.entity.Announcement;
import com.route.lms.user.dto.PersonResponse;

import java.time.LocalDateTime;

public record AnnouncementResponse(Long id, Long cohortId, String courseTitle, PersonResponse author, String content,
                                   LocalDateTime createdAt) {

    public static AnnouncementResponse from(Announcement announcement) {
        return new AnnouncementResponse(announcement.getId(), announcement.getCohort().getId(),
                announcement.getCohort().getCourse().getTitle(), PersonResponse.from(announcement.getAuthor()),
                announcement.getContent(), announcement.getCreatedAt());
    }
}
