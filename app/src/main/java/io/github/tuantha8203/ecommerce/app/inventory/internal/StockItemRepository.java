package io.github.tuantha8203.ecommerce.app.inventory.internal;

import jakarta.persistence.LockModeType;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface StockItemRepository extends JpaRepository<StockItem, Long> {

    /**
     * SELECT … FOR UPDATE: khoá dòng tới hết transaction. Transaction khác muốn khoá cùng dòng phải CHỜ
     * (tối đa lock_timeout = 5s, cấu hình ở Hikari). Chỉ dùng được bên trong transaction.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from StockItem s where s.productId = :productId")
    Optional<StockItem> findForUpdate(@Param("productId") Long productId);
}