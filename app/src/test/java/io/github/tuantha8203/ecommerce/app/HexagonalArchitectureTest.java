package io.github.tuantha8203.ecommerce.app;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * ArchUnit đọc BYTECODE của các class đã biên dịch và kiểm tra quy tắc phụ thuộc.
 * Vi phạm → test fail kèm danh sách chính xác class nào phụ thuộc vào class nào.
 */
@DisplayName("Kiến trúc hexagonal của module order")
class HexagonalArchitectureTest {

    private static final String ORDER = "io.github.tuantha8203.ecommerce.app.order";

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("io.github.tuantha8203.ecommerce.app");

    @Test
    @DisplayName("domain chỉ dùng Java chuẩn và chính nó: không Spring, không JPA, không gì khác")
    void domainIsPlainJava() {
        classes()
                .that()
                .resideInAPackage(ORDER + ".domain..")
                .should()
                .onlyDependOnClassesThat()
                .resideInAnyPackage(ORDER + ".domain..", "java..")
                .check(CLASSES);
    }

    @Test
    @DisplayName("application không biết adapter, JPA, Hibernate, web, Spring Data hay module catalog")
    void applicationDoesNotKnowInfrastructure() {
        noClasses()
                .that()
                .resideInAPackage(ORDER + ".application..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        ORDER + ".adapter..",
                        "jakarta.persistence..",
                        "org.hibernate..",
                        "org.springframework.web..",
                        "org.springframework.data..",
                        "io.github.tuantha8203.ecommerce.app.catalog..",
                        "io.github.tuantha8203.ecommerce.app.catalog..",
                        "io.github.tuantha8203.ecommerce.app.inventory..",
                        "io.github.tuantha8203.ecommerce.app.inventory..",
                        "io.github.tuantha8203.ecommerce.app.payment..")
                .check(CLASSES);
    }

    @Test
    @DisplayName("phụ thuộc chỉ chỉ vào trong: adapters → application → domain")
    void dependenciesPointInward() {
        layeredArchitecture()
                .consideringOnlyDependenciesInLayers()
                .layer("Domain")
                .definedBy(ORDER + ".domain..")
                .layer("Application")
                .definedBy(ORDER + ".application..")
                .layer("Adapters")
                .definedBy(ORDER + ".adapter..")
                .whereLayer("Adapters")
                .mayNotBeAccessedByAnyLayer()
                .whereLayer("Application")
                .mayOnlyBeAccessedByLayers("Adapters")
                .whereLayer("Domain")
                .mayOnlyBeAccessedByLayers("Application", "Adapters")
                .check(CLASSES);
    }
}
