package io.github.tuantha8203.ecommerce.app;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

/**
 * Mỗi package cấp một dưới app là một application module.
 * verify(): không có vòng phụ thuộc, chỉ dùng type công khai của module khác, chỉ phụ thuộc module được phép.
 * Như ArchUnit (P21), Modulith đọc bytecode của code chính (không tính code test).
 */
@DisplayName("Ranh giới module (Spring Modulith)")
class ModularityTest {

    static final ApplicationModules MODULES = ApplicationModules.of("io.github.tuantha8203.ecommerce.app");

    @Test
    @DisplayName("module chỉ gọi nhau qua API công khai, đúng phụ thuộc được phép, không có vòng")
    void verifiesModularStructure() {
        MODULES.forEach(System.out::println);
        MODULES.verify();
    }

    @Test
    @DisplayName("sinh sơ đồ và tài liệu module vào target/spring-modulith-docs")
    void writesDocumentation() {
        new Documenter(MODULES).writeDocumentation();
    }
}
