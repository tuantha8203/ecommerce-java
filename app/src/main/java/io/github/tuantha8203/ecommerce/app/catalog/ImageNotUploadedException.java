package io.github.tuantha8203.ecommerce.app.catalog;

class ImageNotUploadedException extends RuntimeException {

    ImageNotUploadedException(String key) {
        super("Chưa có file nào ở key " + key + ": upload lên uploadUrl trước rồi mới xác nhận");
    }
}
