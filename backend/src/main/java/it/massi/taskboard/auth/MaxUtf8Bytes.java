package it.massi.taskboard.auth;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * The maximum length of the text in UTF-8 bytes.
 * <p>
 * Made for the password: BCrypt uses at most 72 <em>bytes</em>, and Spring's encoder throws an
 * {@code IllegalArgumentException} beyond that. {@code @Size} is not enough, because it counts characters.
 */
@Documented
@Constraint(validatedBy = MaxUtf8BytesValidator.class)
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface MaxUtf8Bytes {
    int value();

    String message() default "must be at most {value} bytes";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
