// P49 CQRS: read model lịch sử đơn của module order. Database "order_history", user "order_history" CHỈ có quyền
// readWrite trên database đó (database-per-service, như catalog ở P40).
// Tự chạy khi volume Mongo được tạo LẦN ĐẦU (docker-entrypoint-initdb.d). Volume đã có sẵn: chạy tay một lần.
// Chạy lại nhiều lần vẫn an toàn (cập nhật mật khẩu).
const password = process.env.ORDER_HISTORY_MONGO_PASSWORD;
if (!password) {
    throw new Error("Thiếu ORDER_HISTORY_MONGO_PASSWORD");
}
const history = db.getSiblingDB("order_history");
const roles = [{role: "readWrite", db: "order_history"}];
if (history.getUser("order_history")) {
    history.updateUser("order_history", {pwd: password, roles: roles});
    print("user order_history: đã cập nhật");
} else {
    history.createUser({user: "order_history", pwd: password, roles: roles});
    print("user order_history: đã tạo");
}