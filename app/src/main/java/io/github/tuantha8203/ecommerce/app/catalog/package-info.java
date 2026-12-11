/**
 * Module Catalog: sản phẩm, danh mục, đánh giá, facet, tìm kiếm (MongoDB, P18–P20), ảnh sản phẩm (P34, qua storage).
 * API công khai: các type public ngay trong package này (ProductLookup, ProductSummary…).
 * Package con (mongo…) là nội bộ.
 */
@ApplicationModule(
        displayName = "Catalog",
        allowedDependencies = {"shared", "storage"})
package io.github.tuantha8203.ecommerce.app.catalog;

import org.springframework.modulith.ApplicationModule;
