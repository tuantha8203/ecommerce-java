# ADR-003: Giữ hàng bằng pessimistic locking (SELECT … FOR UPDATE)

- **Trạng thái:** Accepted
- **Ngày:** 2026-12-10
- **Người quyết định:** tuantha8203
- **Plan liên quan:** P26 (optimistic locking), P27 (đo và quyết định), P33 (nhả hàng giữ quá hạn), P40+ (tách
  inventory-service), P89+ (load test)

## Bối cảnh

- Từ P26, đặt hàng **giữ hàng ngay trong transaction của đơn**: đọc `stock_items`, trừ `available`, cộng `reserved`, rồi
  commit cùng lúc với INSERT đơn hàng.
- Spec mục 4.4 đặt hai yêu cầu: **0 đơn bán quá tồn kho**, và checkout có **p95 < 800 ms**.
- Tranh chấp trong ecommerce **không phân bố đều**. Nó dồn vào một số ít sản phẩm (hàng hot, flash sale, mã giảm giá),
  nên nhiều request cùng tranh **một dòng** `stock_items`.
- P26 đã cài optimistic locking (`@Version` + thử lại tối đa 10 lần). Cách này đảm bảo không bán quá, nhưng chưa ai đo
  nó dưới tranh chấp cao. P27 thêm chế độ pessimistic, chọn qua `inventory.locking`, để so sánh hai cách trên cùng một
  bản build.

## Các phương án đã cân nhắc

1. **Optimistic locking** (`@Version` + thử lại ngoài transaction).
    - Ưu: không giữ khoá, không chặn ai; tốt khi xung đột hiếm. Không có deadlock ở bước đọc.
    - Nhược: xung đột chỉ lộ ra lúc commit, khi đó phải làm lại **cả** transaction. Dưới tranh chấp cao, phần lớn công
      sức là chạy lại, và khi hết số lần thử thì khách bị từ chối dù kho còn hàng.
2. **Pessimistic locking** (`SELECT … FOR UPDATE`, `@Lock(PESSIMISTIC_WRITE)`).
    - Ưu: transaction đến sau **chờ** thay vì làm lại; không bao giờ có xung đột phải thử lại.
    - Nhược: giữ khoá và giữ luôn connection trong lúc chờ. Có thể deadlock nếu các transaction khoá nhiều dòng theo thứ
      tự khác nhau. Chỉ có tác dụng trong một database.
3. **UPDATE có điều kiện nguyên tử**:
   `update stock_items set available = available - :n, reserved = reserved + :n where product_id = :id and available >= :n`.
    - Ưu: một câu lệnh, không cần thử lại, khoá dòng trong thời gian ngắn nhất.
    - Nhược: logic nghiệp vụ chuyển vào SQL, bỏ qua entity `StockItem`, khó mở rộng khi có thêm quy tắc (giới hạn theo
      khách, hàng đặt trước…). **Chưa đo trong P27.**
4. **Xếp hàng ngoài database** (Redis `DECR`/Lua, hoặc queue một consumer cho mỗi sản phẩm).
    - Ưu: chịu được flash sale rất lớn.
    - Nhược: thêm một hệ thống giữ dữ liệu gốc, phải đồng bộ với PostgreSQL. Phức tạp quá mức cần thiết ở giai đoạn này.

## Phương pháp đo

- Script `scripts/bench-stock-locking.sh` (commit trong repo, chạy lại được).
- Máy dev; app và PostgreSQL 18 (Docker) chạy cùng một máy; Hikari pool 10 kết nối; `lock_timeout = 5s`; tắt log SQL.
- Khởi động JIT bằng 300 request rồi bỏ kết quả. Mỗi kịch bản 50 request đồng thời. Kho luôn đủ hàng, nên mọi lỗi đều do
  tranh chấp, không phải hết hàng.
- Kịch bản:
    - `hot`: 500 đơn cùng mua **một** sản phẩm;
    - `spread`: 500 đơn mua ngẫu nhiên trong 20 sản phẩm;
    - `pairs`: 300 đơn, mỗi đơn 2 sản phẩm, đơn chẵn và đơn lẻ đảo thứ tự hai sản phẩm.

## Kết quả

| Kịch bản     | Cách khoá                             | 201     | 409              | Thời gian    | Throughput      | Thử lại | p50        | p95        | max        |
|--------------|---------------------------------------|---------|------------------|--------------|-----------------|---------|------------|------------|------------|
| hot (500)    | optimistic                            | 441     | **59**           | 3.15 s       | 140.0 đơn/s     | 1962    | 193 ms     | 840 ms     | 1076 ms    |
| hot (500)    | **pessimistic**                       | **500** | 0                | 1.83 s       | **273.2 đơn/s** | 0       | 160 ms     | **268 ms** | 369 ms     |
| spread (500) | optimistic                            | 500     | 0                | 1.08 s       | 463.0 đơn/s     | 86      | 22 ms      | 60 ms      | 220 ms     |
| spread (500) | **pessimistic**                       | 500     | 0                | 0.99 s       | 505.1 đơn/s     | 0       | 26 ms      | 45 ms      | 70 ms      |
| pairs (300)  | optimistic                            | 259     | **41**           | 1.74 s       | 148.9 đơn/s     | 1161    | 144 ms     | 685 ms     | 754 ms     |
| pairs (300)  | **pessimistic**                       | **300** | 0                | 1.07 s       | **280.4 đơn/s** | 0       | 147 ms     | 261 ms     | 325 ms     |
| pairs (300)  | pessimistic **không sắp thứ tự khoá** | 198     | 94 (+8 lỗi khác) | **696.45 s** | **0.3 đơn/s**   | 1613    | 110 271 ms | 184 617 ms | 202 700 ms |

Nhận xét:

- **Tranh chấp cao (hot, pairs):**
    - Pessimistic đạt throughput **gần gấp đôi** và p95 thấp hơn **3 lần**.
    - Quan trọng hơn: optimistic **từ chối oan 11.8% khách ở kịch bản hot (59/500) và 13.7% ở kịch bản pairs (41/300)
      trong khi kho vẫn còn hàng**, vì các đơn đó thử đủ 10 lần mà vẫn xung đột. Riêng việc này đã là lỗi nghiệp vụ.
- **Tranh chấp thấp (spread):** hai cách tương đương nhau; chênh khoảng 9% nằm trong sai số của một lần đo. Optimistic
  vẫn có 86 lần thử lại.
- **Không sắp thứ tự khoá thì là thảm hoạ.**
    - PostgreSQL phát hiện **658 deadlock**, mỗi deadlock tốn khoảng 1 giây (`deadlock_timeout`) trước khi một bên bị
      huỷ.
    - Có những lần chờ khoá kéo đủ 5 giây.
    - Các transaction đang chờ giữ luôn connection, nên pool 10 kết nối cạn và mọi request khác cũng phải xếp hàng.
    - Throughput giảm khoảng **900 lần**.

## Quyết định

Chúng ta chọn **phương án 2: pessimistic locking làm mặc định** (`inventory.locking: pessimistic`), với các điều kiện
**bắt buộc**:

1. **Khoá theo thứ tự cố định:** gộp các dòng của cùng sản phẩm và giữ hàng theo `productId` tăng dần (`TreeMap`), cộng
   thêm `hibernate.order_updates: true`. Mọi đoạn code sau này khoá nhiều dòng `stock_items` đều phải theo đúng thứ tự
   này.
2. **Không chờ khoá vô hạn:** `SET lock_timeout = '5s'` cho mỗi kết nối (Hikari `connection-init-sql`).
3. **Transaction ngắn:** khoá được lấy **sau** khi đã tra giá (catalog) và domain đã kiểm tra xong. Không gọi dịch vụ
   bên ngoài hay làm I/O chậm khi đang giữ khoá.
4. **Giữ các lưới an toàn:** `@Version` vẫn còn trên `StockItem`. Vòng thử lại bắt `ConcurrencyFailureException`, gồm cả
   deadlock và hết thời gian chờ khoá.

Optimistic được giữ lại làm **tuỳ chọn cấu hình** và vẫn có test (`OptimisticOrderStockConcurrencyTest`), để so sánh lại
khi điều kiện thay đổi.

## Hệ quả

**Tích cực**

- Không bán quá và **không từ chối oan** khi kho còn hàng, kể cả với sản phẩm hot.
- Độ trễ ổn định hơn: p95 268 ms so với 840 ms ở kịch bản hot, nằm trong mục tiêu 800 ms của spec.
- Bớt hàng nghìn lần làm lại transaction, tức bớt tải CPU, tải database và log.

**Tiêu cực và rủi ro**

- **Throughput của một sản phẩm bị giới hạn** bởi thời gian giữ khoá: khoảng 270 đơn/s trên máy dev. Flash sale lớn hơn
  mức đó cần phương án 3 hoặc 4.
- Transaction đang chờ khoá **giữ connection**. Một sản phẩm hot có thể làm cạn pool và làm chậm cả các request không
  liên quan. Cần theo dõi thời gian chờ pool và thời gian chờ khoá (P57+).
- **Deadlock nếu vi phạm điều kiện 1.** Phép đo cho thấy hậu quả rất nặng, nên điều kiện này phải được nêu rõ trong code
  review.
- Khoá chỉ có tác dụng **trong một database**. Khi tách inventory-service (P40+), việc giữ hàng sẽ là transaction cục bộ
  trong inventory-service, kết hợp với saga và sự kiện `InventoryReserved`/`InventoryRejected`. Quyết định này sẽ được
  xem lại lúc đó.

**Việc cần làm sau**

- Đo lại bằng công cụ load test thật, có mạng thật (P89+). Cân nhắc phương án 3 nếu quy tắc giữ hàng vẫn đơn giản.
- Thêm metric thời gian chờ khoá và thời gian chờ pool (P58).

## Hạn chế của phép đo

- Một máy, mỗi kịch bản đo một lần, app và database chung máy, không có độ trễ mạng giữa chúng. Con số tuyệt đối không
  mang sang production được; chỉ **xu hướng và tỉ lệ** là đáng tin.
- Pool chỉ có 10 kết nối, nên 50 request đồng thời luôn phải xếp hàng chờ pool ở cả hai cách. Pool lớn hơn sẽ làm
  optimistic xung đột nhiều hơn, và làm pessimistic phải chờ khoá lâu hơn.