package it.massi.taskboard.auth;

import java.nio.charset.StandardCharsets;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * The check behind {@link MaxUtf8Bytes}.
 */
public class MaxUtf8BytesValidator implements ConstraintValidator<MaxUtf8Bytes, String> {
    private int max;

    @Override
    public void initialize(MaxUtf8Bytes annotation) {
        this.max = annotation.value();
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        // like the standard constraints, null is someone else's job (@NotBlank)
        return value == null || value.getBytes(StandardCharsets.UTF_8).length <= max;
    }
}
