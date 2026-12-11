package io.github.tuantha8203.ecommerce.app.catalog;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.regex.Pattern;

public class SkuValidator implements ConstraintValidator<Sku, String> {

    private static final Pattern SKU_FORMAT = Pattern.compile("^[A-Z0-9]+(-[A-Z0-9]+)*$");
    private static final int MIN_LENGTH = 3;
    private static final int MAX_LENGTH = 32;

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        // null/rỗng để @NotBlank báo, tránh một trường bị báo 2 lỗi cho cùng một nguyên nhân
        if (value == null || value.isBlank()) {
            return true;
        }
        return value.length() >= MIN_LENGTH
                && value.length() <= MAX_LENGTH
                && SKU_FORMAT.matcher(value).matches();
    }
}
