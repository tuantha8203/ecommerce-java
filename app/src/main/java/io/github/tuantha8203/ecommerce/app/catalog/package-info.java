/**
 * Module Catalog: sản phẩm, danh mục, đánh giá, facet, tìm kiếm (MongoDB, P18–P20).
 * API công khai: các type public ngay trong package này (ProductLookup, ProductSummary…).
 * Package con (mongo…) là nội bộ.
 */
@ApplicationModule(displayName = "Catalog", allowedDependencies = "shared")
package io.github.tuantha8203.ecommerce.app.catalog;

import org.springframework.modulith.ApplicationModule;