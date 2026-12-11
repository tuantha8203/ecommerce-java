package io.github.tuantha8203.ecommerce.app.catalog;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Documented
@Constraint(validatedBy = SkuValidator.class)
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface Sku {

    String message() default
            "phải gồm chữ in hoa và số, ngăn cách bằng một dấu gạch ngang, dài 3-32 ký tự (ví dụ AO-THUN-001)";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
