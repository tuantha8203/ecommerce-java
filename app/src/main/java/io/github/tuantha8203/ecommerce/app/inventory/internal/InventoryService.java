package io.github.tuantha8203.ecommerce.app.inventory.internal;

import io.github.tuantha8203.ecommerce.app.catalog.ProductLookup;
import io.github.tuantha8203.ecommerce.app.inventory.Inventory;

import java.time.Clock;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class InventoryService implements Inventory {

    private final StockItemRepository stockItems;
    private final ProductLookup products;
    private final Clock clock;

    InventoryService(StockItemRepository stockItems, ProductLookup products, Clock clock) {
        this.stockItems = stockItems;
        this.products = products;
        this.clock = clock;
    }

    /**
     * REQUIRED: tham gia transaction của đơn hàng. Chỉ sửa entity trong bộ nhớ; UPDATE kèm kiểm tra version
     * được Hibernate gửi lúc flush/commit (dirty checking, P11).
     */
    @Override
    @Transactional
    public void reserve(Long productId, int quantity) {
        stockItems.findById(productId).ifPresent(item -> item.reserve(quantity, clock.instant()));
    }

    @Transactional(readOnly = true)
    StockLevel level(Long productId) {
        return stockItems.findById(productId).map(StockLevel::from).orElseThrow(() -> new StockItemNotFoundException(productId));
    }

    /**
     * Tạo mới hoặc cập nhật. flush ngay để response trả đúng version mới.
     */
    @Transactional
    StockLevel setAvailable(Long productId, int available) {
        if (products.findById(productId).isEmpty()) {
            throw new UnknownProductException(productId);
        }
        StockItem item = stockItems.findById(productId).map(existing -> {
            existing.setAvailable(available, clock.instant());
            return existing;
        }).orElseGet(() -> new StockItem(productId, available, clock.instant()));
        return StockLevel.from(stockItems.saveAndFlush(item));
    }
}