package io.github.tuantha8203.ecommerce.app.inventory.internal;

import io.github.tuantha8203.ecommerce.app.catalog.ProductLookup;
import io.github.tuantha8203.ecommerce.app.inventory.Inventory;
import java.time.Clock;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class InventoryService implements Inventory {

    private static final Logger log = LoggerFactory.getLogger(InventoryService.class);

    private final StockItemRepository stockItems;
    private final ProductLookup products;
    private final Clock clock;
    private final LockingMode lockingMode;

    InventoryService(
            StockItemRepository stockItems,
            ProductLookup products,
            Clock clock,
            @Value("${inventory.locking:pessimistic}") LockingMode lockingMode) {
        this.stockItems = stockItems;
        this.products = products;
        this.clock = clock;
        this.lockingMode = lockingMode;
        log.info("Giữ hàng dùng {} locking", lockingMode);
    }

    /**
     * REQUIRED: tham gia transaction của đơn hàng.
     */
    @Override
    @Transactional
    public void reserve(Long productId, int quantity) {
        loadForWrite(productId).ifPresent(stock -> stock.reserve(quantity, clock.instant()));
    }

    @Override
    @Transactional
    public void release(Long productId, int quantity) {
        loadForWrite(productId).ifPresent(stock -> stock.release(quantity, clock.instant()));
    }

    @Override
    @Transactional
    public void fulfill(Long productId, int quantity) {
        loadForWrite(productId).ifPresent(stock -> stock.fulfill(quantity, clock.instant()));
    }

    /**
     * OPTIMISTIC: đọc thường, xung đột lộ ra lúc commit. PESSIMISTIC (mặc định, ADR-003): khoá dòng ngay khi đọc.
     * Cả hai đều giữ @Version: với pessimistic, kiểm tra version luôn qua (không ai ghi chen được).
     */
    private Optional<StockItem> loadForWrite(Long productId) {
        return switch (lockingMode) {
            case OPTIMISTIC -> stockItems.findById(productId);
            case PESSIMISTIC -> stockItems.findForUpdate(productId);
        };
    }

    @Transactional(readOnly = true)
    StockLevel level(Long productId) {
        return stockItems
                .findById(productId)
                .map(StockLevel::from)
                .orElseThrow(() -> new StockItemNotFoundException(productId));
    }

    /**
     * Tạo mới hoặc cập nhật. flush ngay để response trả đúng version mới.
     */
    @Transactional
    StockLevel setAvailable(Long productId, int available) {
        if (products.findById(productId).isEmpty()) {
            throw new UnknownProductException(productId);
        }
        StockItem item = stockItems
                .findById(productId)
                .map(existing -> {
                    existing.setAvailable(available, clock.instant());
                    return existing;
                })
                .orElseGet(() -> new StockItem(productId, available, clock.instant()));
        return StockLevel.from(stockItems.saveAndFlush(item));
    }
}
