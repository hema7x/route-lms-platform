package com.route.lms.schedule.dto;

import java.time.LocalDateTime;

public record ScheduleEvent(LocalDateTime at, Kind kind, String title, String subtitle, boolean allDay, String url,
                            String link) {

    public enum Kind {
        LIVE, DUE, GROUP
    }
}
