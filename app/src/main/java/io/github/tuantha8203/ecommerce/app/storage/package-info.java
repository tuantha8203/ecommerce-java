/**
 * Module Storage (P34): lưu file (object) ngoài database. API công khai ở package này; S3 nằm trong internal.
 * Ai cần lưu file (catalog, sau này hoá đơn PDF…) phụ thuộc vào ObjectStorage, không phụ thuộc AWS SDK.
 */
@ApplicationModule(
        displayName = "Storage",
        allowedDependencies = {})
package io.github.tuantha8203.ecommerce.app.storage;

import org.springframework.modulith.ApplicationModule;
