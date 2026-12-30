package com.route.lms.user.dto;

import jakarta.validation.constraints.NotNull;

public record EmailPreferences(@NotNull Boolean grades, @NotNull Boolean news, @NotNull Boolean posts,
                               @NotNull Boolean due) {
}
