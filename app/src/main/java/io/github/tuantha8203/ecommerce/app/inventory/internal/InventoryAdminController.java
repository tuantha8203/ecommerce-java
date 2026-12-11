package io.github.tuantha8203.ecommerce.app.inventory.internal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * P35+ sẽ giới hạn cho ADMIN.
 */
@Tag(name = "Inventory (admin)", description = "Khai báo tồn kho")
@RestController
@RequestMapping("/api/v1/admin/inventory")
public class InventoryAdminController {

    private final InventoryService inventory;

    InventoryAdminController(InventoryService inventory) {
        this.inventory = inventory;
    }

    @GetMapping("/{productId}")
    @Operation(summary = "Xem tồn kho của một sản phẩm")
    public StockLevel get(@PathVariable Long productId) {
        return inventory.level(productId);
    }

    @PutMapping("/{productId}")
    @Operation(summary = "Đặt số hàng có thể bán", description = "Tạo mới nếu chưa có. Hàng đang giữ không đổi.")
    public StockLevel put(@PathVariable Long productId, @Valid @RequestBody StockRequest request) {
        return inventory.setAvailable(productId, request.available());
    }
}
