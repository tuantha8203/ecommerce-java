/**
 * Module Cart: hiện là demo tính giá giỏ hàng từ các plan đầu (InMemoryProductPriceRepository).
 * P25 sẽ làm giỏ hàng thật bằng Redis; khi đó cart sẽ lấy giá qua ProductLookup và thêm "catalog" vào đây.
 */
@ApplicationModule(displayName = "Cart", allowedDependencies = {})
package io.github.tuantha8203.ecommerce.app.cart;

import org.springframework.modulith.ApplicationModule;