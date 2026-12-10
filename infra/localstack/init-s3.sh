#!/bin/sh
# Chạy MỘT lần khi LocalStack sẵn sàng (thư mục ready.d). Tạo bucket ảnh sản phẩm.
# Bucket là HẠ TẦNG: trên AWS thật do Terraform tạo (P79); app không có (và không nên có) quyền tạo bucket.
set -eu
awslocal s3 mb s3://ecommerce-product-images