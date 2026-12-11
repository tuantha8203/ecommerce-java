package io.github.tuantha8203.ecommerce.app.order.domain;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.constructors;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Quy tắc HÌNH DẠNG của domain: bất biến về cấu trúc, ArchUnit kiểm tra được. Bất biến về dữ liệu nằm ở OrderTest.
 */
@DisplayName("Hình dạng của domain model")
class DomainModelRulesTest {

    private static final String DOMAIN = "io.github.tuantha8203.ecommerce.app.order.domain";

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(DOMAIN);

    @Test
    @DisplayName("mọi field trong domain đều final: không gì đổi được sau khi tạo")
    void fieldsAreFinal() {
        fields().that()
                .areDeclaredInClassesThat()
                .resideInAPackage(DOMAIN + "..")
                .should()
                .beFinal()
                .check(CLASSES);
    }

    @Test
    @DisplayName("domain không có setter")
    void noSetters() {
        noMethods()
                .that()
                .areDeclaredInClassesThat()
                .resideInAPackage(DOMAIN + "..")
                .should()
                .haveNameStartingWith("set")
                .check(CLASSES);
    }

    @Test
    @DisplayName("Order chỉ tạo được qua place/restore: constructor private")
    void aggregateHasNoPublicConstructor() {
        constructors().that().areDeclaredIn(Order.class).should().bePrivate().check(CLASSES);
    }
}
