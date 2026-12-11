# ADR-0004: Tách catalog-service khỏi monolith theo Strangler Fig, database riêng

- **Trạng thái:** Đã chấp nhận
- **Ngày:** 2026-12-11
- **Plan:** P40
- **Liên quan:** ADR-0001 (modular monolith), ADR-0002 (catalog trên MongoDB)

## Bối cảnh

Từ Phase 5, mỗi bounded context sẽ thành một service riêng. Catalog được tách đầu tiên vì:

- Ranh giới hẹp nhất: module khác chỉ dùng một interface `ProductLookup` (`findById`, `findAllById`).
- Dữ liệu đã tách khỏi PostgreSQL từ ADR-0002 (V6 bỏ khoá ngoại, V7 xoá bảng): toàn bộ nằm trong MongoDB.
- Đọc nhiều, ghi ít, tải khác hẳn phần còn lại → hưởng lợi nhất khi scale riêng (P70).

## Quyết định

1. **Strangler Fig, không viết lại.** Ba bước, mỗi bước build và test pass:
   service mới chạy SONG SONG (copy code + dữ liệu) → monolith chuyển sang gọi service mới → xoá code cũ khỏi monolith.
2. **Database-per-service, thực thi bằng quyền:** database `catalog` trên cùng server MongoDB, user `catalog` chỉ có
   `readWrite` trên database đó. Monolith bỏ hẳn thư viện MongoDB, S3, LocalStack.
3. **Monolith giữ interface `ProductLookup`**, đổi cài đặt sang `HttpProductLookup` (RestClient) gọi
   `GET /api/v1/products/summaries?ids=…` (tối đa 100 id mỗi request, monolith tự chia lô). Cart, inventory, order không
   đổi.
4. **Client gọi thẳng catalog-service (:8081)** cho tới khi có API Gateway (P42); không viết proxy trong monolith rồi
   lại xoá.
5. **Thư viện `common` chỉ chứa hạ tầng** (Problem Details, lỗi chung, role Keycloak), nạp qua auto-configuration.
   Không có code nghiệp vụ trong `common`.
6. **Cùng realm và audience Keycloak:** một token dùng được cho cả hai service.
7. **Chuyển dữ liệu một lần** (`mongodump | mongorestore`, `ecommerce.*` → `catalog.*`), cắt chuyển trong cùng PR:
   không có giai đoạn ghi song song.

## Hệ quả

**Tích cực**

- Catalog deploy và scale độc lập. Monolith nhẹ hơn (bỏ khoảng 4.200 dòng, 3 hạ tầng: MongoDB, S3, LocalStack).
- Ranh giới được thực thi bằng cấu trúc: monolith không có thư viện, cũng không có quyền để đọc dữ liệu sản phẩm.
- Hợp đồng giữa hai service hiện rõ: hình dạng JSON của `ProductSummary`.

**Tiêu cực, việc phải làm tiếp**

- Lời gọi trong tiến trình thành lời gọi mạng trên đường đi của giỏ hàng và đặt hàng: chậm hơn và có thể lỗi.
  Đo được: tắt catalog-service → `GET /api/v1/cart` trả 500. Chưa có timeout → **P41** (timeout), **P48** (circuit
  breaker).
  *Cập nhật P41:* đã có timeout (connect 1s, read 2s). Catalog tắt → 503 `UNREACHABLE` ngay; catalog treo → 503
  `TIMEOUT` sau ~2s, không còn treo. Vẫn chưa có retry hay circuit breaker → **P48**.
- Client phải biết hai địa chỉ (:8080, :8081) → **P42** (gateway).
  *Cập nhật P42:* gateway ở :8000 là địa chỉ duy nhất cho client; :8080 và :8081 thành địa chỉ nội bộ, header `Location` cũng trỏ về :8000.
- Đổi field trong `ProductSummary` ở một bên làm vỡ bên kia mà không test nào phát hiện → **P50** (contract test).
- Database `ecommerce` của MongoDB vẫn còn bản copy dữ liệu catalog cũ, không ai đọc → xoá sau khi ổn định (backlog).
- `common` là điểm ghép nối giữa các service: giữ nó nhỏ, chỉ hạ tầng, nếu không sẽ thành "distributed monolith".
- Hạ tầng test (TestJwts, TestJwtConfiguration…) và `RequiredSecrets` đang bị nhân đôi ở hai module (backlog).

## Các phương án đã cân nhắc

| Phương án                                                    | Vì sao không chọn                                                                    |
|--------------------------------------------------------------|--------------------------------------------------------------------------------------|
| Viết lại catalog từ đầu (big bang)                           | Rủi ro cao, mất hành vi đã được test kiểm; Strangler giữ nguyên code và test         |
| catalog-service đọc chung database `ecommerce`               | Hai service chung schema = vẫn ghép chặt; đổi cấu trúc dữ liệu phải phối hợp cả hai  |
| Container MongoDB riêng cho catalog                          | Cô lập mạnh hơn nhưng tốn tài nguyên ở dev; quyền theo user đã đủ chặn truy cập chéo |
| Monolith làm proxy `/api/v1/products/**`                     | Code tạm, bị gateway (P42) thay ngay sau đó                                          |
| Monolith giữ bản sao dữ liệu sản phẩm, cập nhật bằng sự kiện | Cần Kafka (P44) và chấp nhận dữ liệu cũ; để dành cho read model (P49)                |