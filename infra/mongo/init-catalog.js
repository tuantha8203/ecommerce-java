// P40 database-per-service: database "catalog" và user "catalog" CHỈ có quyền readWrite trên database đó.
// User root (MONGO_USER) vẫn có mọi quyền, chỉ dùng cho việc quản trị (tạo user, chuyển dữ liệu).
// Tự chạy khi volume Mongo được tạo LẦN ĐẦU (docker-entrypoint-initdb.d).
// Volume đã có sẵn: chạy tay một lần, lệnh ở bước B3. Chạy lại nhiều lần vẫn an toàn (cập nhật mật khẩu).
const password = process.env.CATALOG_MONGO_PASSWORD;
if (!password) {
    throw new Error("Thiếu CATALOG_MONGO_PASSWORD");
}
const catalog = db.getSiblingDB("catalog");
const roles = [{ role: "readWrite", db: "catalog" }];
if (catalog.getUser("catalog")) {
    catalog.updateUser("catalog", { pwd: password, roles: roles });
    print("user catalog: đã cập nhật");
} else {
    catalog.createUser({ user: "catalog", pwd: password, roles: roles });
    print("user catalog: đã tạo");
}