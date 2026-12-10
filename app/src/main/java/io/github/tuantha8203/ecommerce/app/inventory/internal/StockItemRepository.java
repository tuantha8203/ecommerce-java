package io.github.tuantha8203.ecommerce.app.inventory.internal;

import org.springframework.data.jpa.repository.JpaRepository;

interface StockItemRepository extends JpaRepository<StockItem, Long> {
}