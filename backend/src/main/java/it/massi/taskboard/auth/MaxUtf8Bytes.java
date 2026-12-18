package it.massi.taskboard.auth;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * The text, written in UTF-8, must not be longer than {@link #value()} bytes.
 * <p>
 * Made for the password: BCrypt uses at most 72 <em>bytes</em>, and Spring's encoder throws an
 * {@code IllegalArgumentException} beyond that (it would become a 500). {@code @Size} is not
 * enough: it counts characters, and "è" is one character but two bytes.
 */
@Documented
@Constraint(validatedBy = MaxUtf8BytesValidator.class)
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface MaxUtf8Bytes {

    /** @return the maximum number of bytes */
    int value();

    /** @return the message when the rule is broken */
    String message() default "must be at most {value} bytes";

    /** @return the validation groups (required by Bean Validation, not used) */
    Class<?>[] groups() default {};

    /** @return the payload (required by Bean Validation, not used) */
    Class<? extends Payload>[] payload() default {};
}
