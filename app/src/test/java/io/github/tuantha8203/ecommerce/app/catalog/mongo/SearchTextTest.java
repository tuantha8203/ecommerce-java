package io.github.tuantha8203.ecommerce.app.catalog.mongo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Chuẩn hoá văn bản tìm kiếm")
class SearchTextTest {

    @Test
    @DisplayName("chữ thường, bỏ mọi dấu tiếng Việt, đ → d, gộp khoảng trắng")
    void normalizesVietnamese() {
        assertThat(SearchText.normalize("Điện Thoại  X1")).isEqualTo("dien thoai x1");
        assertThat(SearchText.normalize("ÁO THUN Cổ Tròn")).isEqualTo("ao thun co tron");
        assertThat(SearchText.normalize("Quần jean ống đứng")).isEqualTo("quan jean ong dung");
        assertThat(SearchText.normalize("Ưu đãi Ơ Ă Â")).isEqualTo("uu dai o a a");
        assertThat(SearchText.normalize("  nhiều   khoảng trắng ")).isEqualTo("nhieu khoang trang");
        assertThat(SearchText.normalize(null)).isNull();
    }
}
