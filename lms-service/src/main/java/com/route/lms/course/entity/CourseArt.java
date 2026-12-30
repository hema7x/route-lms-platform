package com.route.lms.course.entity;

import java.util.Set;
import java.util.stream.Collectors;

public final class CourseArt {

    public static final String COVERS = "cup|db|leaf|hex|dial|test|book";

    private CourseArt() {
    }

    public static String of(Course course) {
        if (course.getCover() != null) {
            return course.getCover();
        }
        Set<String> tags = course.getTags().stream().map(Tag::getName).collect(Collectors.toSet());
        if (tags.contains("testing")) {
            return "test";
        }
        if (tags.contains("spring")) {
            return "leaf";
        }
        if (tags.contains("java")) {
            return "cup";
        }
        return tags.stream().anyMatch(tag -> tag.matches(".*(sql|data|oracle).*")) ? "db" : "book";
    }
}
