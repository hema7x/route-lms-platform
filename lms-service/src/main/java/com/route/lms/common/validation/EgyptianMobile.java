package com.route.lms.common.validation;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.regex.Pattern;

/** 01, then 0, 1, 2 or 5, then 8 digits. Null is valid: combine with {@code @NotNull} when required. */
@Documented
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = EgyptianMobile.Validator.class)
public @interface EgyptianMobile {

    String message() default "must be an Egyptian mobile number, for example 01012345678";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<EgyptianMobile, String> {

        private static final Pattern MOBILE = Pattern.compile("01[0125][0-9]{8}");

        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            return value == null || MOBILE.matcher(value).matches();
        }
    }
}
