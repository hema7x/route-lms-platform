package com.route.lms.user.dto;

import com.route.lms.user.entity.User;

public record PersonResponse(Long id, String name, String photoUrl) {

    public static PersonResponse from(User user) {
        return user == null ? null : new PersonResponse(user.getId(), user.getFullName(), photoUrl(user));
    }

    public static String photoUrl(User user) {
        return user.getPhotoKey() == null ? null : "/api/v1/photos/" + user.getPhotoKey();
    }
}
