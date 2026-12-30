package com.route.lms.user.dto;

import com.route.lms.user.entity.AccountStatus;
import com.route.lms.user.entity.Role;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record UserSearch(String q, Role role, AccountStatus status, @Min(0) Integer page,
                         @Min(1) @Max(50) Integer size) {

    public UserSearch {
        page = page == null ? 0 : page;
        size = size == null ? 20 : size;
    }
}
