package io.github.tuantha8203.ecommerce.app;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.mock.env.MockEnvironment;

class RequiredSecretsTest {

    @Test
    void allPresent_passes() {
        var env = new MockEnvironment().withProperty("POSTGRES_PASSWORD", "x").withProperty("REDIS_PASSWORD", "x");

        assertThatCode(() -> RequiredSecrets.check(env)).doesNotThrowAnyException();
    }

    @Test
    void missingOrBlank_listedByName_valueNeverPrinted() {
        var env = new MockEnvironment()
                .withProperty("POSTGRES_PASSWORD", "do-not-print-me")
                .withProperty("REDIS_PASSWORD", "   "); // chỉ có khoảng trắng = thiếu

        assertThatThrownBy(() -> RequiredSecrets.check(env))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("REDIS_PASSWORD")
                .hasMessageNotContaining("POSTGRES_PASSWORD") // biến có giá trị không bị liệt kê
                .hasMessageNotContaining("do-not-print-me"); // giá trị không bao giờ bị in
    }

    @Test
    void mongoPasswordNoLongerRequired_P40() {
        // Monolith không còn kết nối MongoDB: dữ liệu sản phẩm thuộc về catalog-service
        var env = new MockEnvironment();

        assertThatThrownBy(() -> RequiredSecrets.check(env)).hasMessageNotContaining("MONGO_PASSWORD");
    }

    @Test
    void initializer_failsBeforeRefresh() {
        var context = new GenericApplicationContext();
        context.setEnvironment(new MockEnvironment());

        assertThatThrownBy(() -> new RequiredSecrets().initialize(context)).isInstanceOf(IllegalStateException.class);
        // Context chưa refresh: không bean nào được tạo
    }
}
