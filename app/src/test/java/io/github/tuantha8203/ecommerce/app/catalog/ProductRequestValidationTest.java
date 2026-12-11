package io.github.tuantha8203.ecommerce.app.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.math.BigDecimal;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("ProductRequest validation")
class ProductRequestValidationTest {

    private static final Long CATEGORY_ID = 1L;

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeFactory() {
        factory.close();
    }

    @Test
    @DisplayName("request hợp lệ không có lỗi nào")
    void validRequestHasNoViolations() {
        assertThat(invalidFields(validRequest())).isEmpty();
    }

    @Test
    @DisplayName("thiếu sku, name, price, categoryId → báo lỗi đúng 4 trường đó")
    void missingRequiredFieldsAreReported() {
        ProductRequest request = new ProductRequest(null, "  ", null, null, null);

        assertThat(invalidFields(request)).containsExactlyInAnyOrder("sku", "name", "price", "categoryId");
    }

    @ParameterizedTest(name = "giá {0} không hợp lệ")
    @ValueSource(strings = {"0", "-5", "150000.5", "1000000000000"})
    void rejectsInvalidPrice(String price) {
        ProductRequest request = new ProductRequest("AO-THUN-001", "Ao thun", null, new BigDecimal(price), CATEGORY_ID);

        assertThat(invalidFields(request)).containsExactly("price");
    }

    @ParameterizedTest(name = "SKU \"{0}\" không hợp lệ")
    @ValueSource(
            strings = {
                "ao-thun-001",
                "AO THUN",
                "AB",
                "AO--THUN",
                "-AO",
                "AO-",
                "AO_THUN",
                "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456"
            })
    void rejectsInvalidSku(String sku) {
        ProductRequest request = new ProductRequest(sku, "Ao thun", null, new BigDecimal("150000"), CATEGORY_ID);

        assertThat(invalidFields(request)).containsExactly("sku");
    }

    @ParameterizedTest(name = "SKU \"{0}\" hợp lệ")
    @ValueSource(strings = {"ABC", "AO-THUN-001", "SKU123", "A1-B2-C3"})
    void acceptsValidSku(String sku) {
        ProductRequest request = new ProductRequest(sku, "Ao thun", null, new BigDecimal("150000"), CATEGORY_ID);

        assertThat(invalidFields(request)).isEmpty();
    }

    @Test
    @DisplayName("SKU rỗng chỉ bị @NotBlank báo, @Sku không báo trùng")
    void blankSkuIsReportedOnce() {
        ProductRequest request = new ProductRequest("", "Ao thun", null, new BigDecimal("150000"), CATEGORY_ID);

        Set<ConstraintViolation<ProductRequest>> violations = validator.validate(request);

        assertThat(violations).hasSize(1);
        assertThat(violations.iterator().next().getPropertyPath().toString()).isEqualTo("sku");
    }

    private static ProductRequest validRequest() {
        return new ProductRequest("AO-THUN-001", "Ao thun nam", "Cotton 100%", new BigDecimal("150000"), CATEGORY_ID);
    }

    private static Set<String> invalidFields(ProductRequest request) {
        return validator.validate(request).stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(Collectors.toSet());
    }
}
