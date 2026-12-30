package com.route.lms.course.dto;

import com.route.lms.course.entity.CourseArt;
import com.route.lms.course.entity.CourseLevel;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record CourseRequest(
        @NotNull @Size(min = 3, max = 150) String title,
        @NotBlank String description,
        @NotNull CourseLevel level,
        Long prerequisiteId,
        @Size(max = 20) List<@NotBlank @Size(max = 50) String> tags,
        @Size(max = 8) List<@NotBlank @Size(max = 200) String> learn,
        @Pattern(regexp = CourseArt.COVERS, message = "is not a known cover") String cover,
        @DecimalMin("0") @DecimalMax("100000") @Digits(integer = 6, fraction = 2) BigDecimal price,
        @Size(max = 5000) String about,
        @Size(max = 8) List<@NotBlank @Size(max = 200) String> audience,
        @Size(max = 8) List<@NotBlank @Size(max = 200) String> requirements) {

    public CourseRequest {
        title = title == null ? null : title.strip();
        tags = tags == null ? List.of() : tags;
        learn = lines(learn);
        audience = lines(audience);
        requirements = lines(requirements);
        price = price == null ? BigDecimal.ZERO : price;
        about = about == null || about.isBlank() ? null : about.strip();
    }

    private static List<String> lines(List<String> values) {
        return values == null ? List.of()
                : values.stream().map(line -> line.strip().replaceAll("\\s+", " ")).toList();
    }
}
