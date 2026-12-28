package com.route.lms.enrollment.service;

public final class Progress {

    private Progress() {
    }

    public static int percent(long completed, long total) {
        return total == 0 ? 0 : Math.toIntExact(Math.round(completed * 100.0 / total));
    }
}
