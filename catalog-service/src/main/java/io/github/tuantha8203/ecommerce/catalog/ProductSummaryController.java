package io.github.tuantha8203.ecommerce.catalog;

import jakarta.validation.constraints.Size;
import java.util.Comparator;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * P40: API cho service KHÁC (monolith: giỏ hàng, tồn kho, đặt hàng) tra cứu nhiều sản phẩm trong MỘT request,
 * tránh N+1 qua mạng. Trước P40 đây là lời gọi Java ProductLookup.findAllById trong cùng tiến trình.
 * Đây là HỢP ĐỒNG giữa hai service: thêm field thì được, đổi tên hay xoá field là làm vỡ monolith (P50: contract test).
 * Đọc thẳng MongoDB, không qua cache: giỏ hàng và đơn hàng cần giá mới nhất.
 */
@RestController
@RequestMapping("/api/v1/products")
class ProductSummaryController {

    static final int MAX_IDS = 100;

    private final ProductLookup products;

    ProductSummaryController(ProductLookup products) {
        this.products = products;
    }

    /**
     * Id không tồn tại thì không có trong kết quả (không phải 404): bên gọi tự quyết định xử lý thế nào.
     * Sắp theo id để kết quả ổn định, dễ so sánh trong test và log.
     */
    @GetMapping("/summaries")
    List<ProductSummary> summaries(@RequestParam @Size(min = 1, max = MAX_IDS) List<Long> ids) {
        return products.findAllById(ids).values().stream()
                .sorted(Comparator.comparing(ProductSummary::id))
                .toList();
    }
}
