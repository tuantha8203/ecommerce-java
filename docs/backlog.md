# Backlog

Kiến thức gặp ngoài plan, để làm sau (quy tắc giữ plan nhỏ trong spec).

- [ ] **`FOR UPDATE SKIP LOCKED`** (gặp ở P33): nhiều instance cùng chạy job, mỗi instance khoá và xử lý một lô dòng
  khác nhau (khác ShedLock: khoá cả job, instance thua bỏ qua lượt). Dự định dùng cho outbox relay ở P46 để chạy 2 relay
  song song
  mà không gửi trùng sự kiện.
- [ ] **File mồ côi trên S3** (gặp ở P34): xin URL + upload nhưng không xác nhận → object nằm mãi trong bucket.
  Hướng: upload vào tiền tố `tmp/` có lifecycle rule tự xoá sau 1 ngày, bước xác nhận copy sang tiền tố chính thức (cùng
  lúc với P79/P84).
- [ ] **Lost update giữa PUT sản phẩm và $push ảnh** (gặp ở P34): `ProductService.update` đọc–sửa–save cả document,
  có thể ghi đè ảnh vừa được xác nhận cùng lúc. Hướng: PUT chỉ `$set` các trường nó quản lý.
- [ ] **`/.well-known/oauth-protected-resource`** (gặp ở P36): Spring Security quảng bá metadata của resource server
  (RFC 9728)
  trong `WWW-Authenticate`, nhưng luật mặc định `anyRequest().hasRole("ADMIN")` có thể chặn endpoint này. Kiểm tra, nếu
  cần thì `permitAll`.
- [ ] **Hai kiểu thân 403** (gặp ở P37): 403 từ filter (`ProblemResponses`) có `"type":"about:blank"` và key theo thứ tự
  cố định;
  403 từ controller (`ProblemDetail` của Spring + Jackson 3) không có `type`, key theo bảng chữ cái. Thống nhất một
  khung.
- [ ] **Audit "ADMIN đặt hộ"** (gặp ở P37): đơn chỉ lưu khách (`customerEmail`), không lưu ai đặt hộ (`Requester.name`).
  Cần `created_by` hoặc log nghiệp vụ.
- [ ] **Email trong URL** (ZAP P38, "Sensitive Information in URL"): `GET /orders?customerEmail=` (chỉ ADMIN) đưa email
  vào log truy cập/proxy. Đổi sang tra theo id khách hoặc POST tìm kiếm.
- [ ] **Gộp giỏ khách vào giỏ người dùng khi đăng nhập** (spec: "giỏ còn nguyên khi đăng nhập lại"): `cart:g:{uuid}` →
  `cart:u:{sub}`, cộng dồn có giới hạn, trong Lua.
- [ ] **ZAP quét chủ động có xác thực** (P38 chỉ quét thụ động, ẩn danh): chạy trong CI ở P73 với token Keycloak của
  user test.
- [ ] **gitleaks trong CI** (P39 → P73): hook pre-commit bỏ qua được bằng `--no-verify` và không chạy ở máy chưa bật
  `core.hooksPath`. CI phải quét mọi PR bằng cùng `.gitleaks.toml`.
- [ ] **Timeout khi gọi catalog-service** (P40 → P41): chưa có timeout; catalog chậm thì giỏ hàng/đặt hàng chậm theo,
  catalog sập → 500 chung chung. Cần timeout + lỗi 503 rõ ràng.
- [ ] **Xoá dữ liệu catalog cũ trong MongoDB `ecommerce`** (P40): `products`, `categories`, `reviews`, `counters` vẫn
  còn bản copy không ai đọc. Xoá khi catalog-service đã ổn định (sau P42).
- [ ] **RequiredSecrets bị nhân đôi** (P40): app và catalog-service mỗi bên một bản. Đưa vào `common`, nhận danh sách
  key.
- [ ] **Hạ tầng test bị nhân đôi** (P40): TestJwts, TestJwtConfiguration, TestSecurityConfiguration ở cả hai module →
  module `test-fixtures` dùng chung (scope test).
- [ ] **TypeMismatch trả "Bad Request" tiếng Anh** (gặp ở P40): `ids=abc` → 400 đúng khung Problem Details nhưng
  title/detail mặc định của Spring. Override `handleTypeMismatch` trong `GlobalExceptionHandler`.
- Saga checkout: timeout/đối soát cho saga kẹt `RESERVING_STOCK` (lệnh vào DLT, inventory sập lâu). Quét `checkout_saga`
  theo `(state, updated_at)`, gửi lại lệnh (inventory idempotent) hoặc huỷ đơn. Nguồn: P47.
- Huỷ đơn vẫn nhả hàng đồng bộ qua `StockReservation`; khi tách inventory thành service, chuyển sang lệnh `ReleaseStock`
  qua saga. Nguồn: P47.
- Thanh toán bị timeout có kết quả không rõ (cổng có thể đã trừ tiền): đối soát với cổng theo orderId / idempotency key
  trước khi cho thanh toán lại. Nguồn: P48.
- Đưa metric `resilience4j_circuitbreaker_state` lên dashboard và alert khi circuit `payment` mở (Phase 7). Nguồn: P48.