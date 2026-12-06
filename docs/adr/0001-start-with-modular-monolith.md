# ADR-001: Bắt đầu bằng modular monolith, tách microservices sau

- **Trạng thái:** Accepted
- **Ngày:** 2026-12-07
- **Người quyết định:** tuantha8203
- **Plan liên quan:** P06 (ghi quyết định), P23 (ép ranh giới module), P40 (bắt đầu tách service)

## Bối cảnh

- Ecommerce Java có 7 bounded context (Identity, Catalog, Inventory, Cart, Order, Payment, Notification). Kiến trúc đích
  là microservices trên Kubernetes (spec mục 3).
- Hiện tại dự án có **1 người phát triển** và **chưa có tính năng nghiệp vụ nào hoàn chỉnh**. Ranh giới giữa các context
  mới là phỏng đoán trên giấy:
    - P04 đặt `ProductPriceRepository` trong package `cart`, nhưng giá sản phẩm có lẽ thuộc về Catalog.
    - Chưa rõ hàng được giữ trong kho lúc thêm vào giỏ hay lúc đặt hàng.
- Mục tiêu của dự án là học, mỗi plan một kiến thức. Microservices kéo theo cùng lúc nhiều kiến thức chưa học: giao tiếp
  qua mạng, nhất quán dữ liệu phân tán (saga, outbox), triển khai nhiều service, distributed tracing.
- Đặt sai ranh giới sau khi đã thành microservices thì sửa rất tốn kém: phải đổi API giữa các service và di chuyển dữ
  liệu giữa các database. Trong cùng một codebase, sửa ranh giới chỉ là di chuyển class giữa các package.

## Các phương án đã cân nhắc

1. **Microservices ngay từ đầu**: 7 service, mỗi service một database, giao tiếp qua HTTP và Kafka.
    - Ưu: giống kiến trúc đích, được học microservices sớm.
    - Nhược: phải giải quyết mạng, nhất quán dữ liệu, triển khai trước khi có tính năng nào. Ranh giới đoán sai thì sửa
      rất đắt. Một người phải vận hành 7 service. Phá vỡ nguyên tắc "1 plan = 1 kiến thức".
2. **Monolith phân lớp truyền thống**: package cấp cao nhất chia theo tầng (`controller/`, `service/`, `repository/`).
    - Ưu: đơn giản, quen thuộc.
    - Nhược: code của mọi context trộn chung trong từng tầng, phụ thuộc chéo tự do. Đến lúc tách service thì gần như
      phải viết lại.
3. **Modular monolith**: một ứng dụng, một lần deploy, nhưng code chia package theo bounded context, và các module chỉ
   gọi nhau qua API công khai.
    - Ưu: vận hành đơn giản như monolith. Ranh giới rõ ràng, sẵn sàng để tách. Sửa ranh giới rẻ. Có transaction ACID
      trong một database khi cần.
    - Nhược: ranh giới chỉ là quy ước nếu không có công cụ kiểm tra. Vẫn dùng chung một database và scale như một khối.

## Quyết định

Chúng ta chọn **phương án 3: modular monolith**.

- Toàn bộ nghiệp vụ nằm trong module Maven `app`. Mỗi bounded context là một package con của
  `io.github.tuantha8203.ecommerce.app`:

```
io.github.tuantha8203.ecommerce.app
├── catalog/        (Phase 1)
├── inventory/      (Phase 3)
├── cart/           (đã có từ P04)
├── order/          (đã có từ P03)
├── payment/        (Phase 3)
└── notification/   (đã có từ P03)
```

- Identity không là package riêng: việc đăng nhập và phân quyền giao cho Keycloak (P36).
- Không chia theo tầng ở cấp cao nhất. Nếu cần tầng thì đặt **bên trong** từng context (hexagonal ở P21).
- Module gọi nhau qua class hoặc interface công khai, không truy cập thẳng phần bên trong (repository, entity) của
  module khác.
- Phase 1–4 chạy như một ứng dụng duy nhất. Từ P40, tách dần thành service theo mẫu Strangler Fig, bắt đầu từ Catalog.

## Hệ quả

**Tích cực**

- Một lần build, một lần deploy, debug bằng một breakpoint. Phase 1–4 tập trung học từng kiến thức mà chưa phải lo hệ
  phân tán.
- Đổi ranh giới chỉ là di chuyển class giữa các package, IDE refactor được.
- Khi sang Phase 5, ranh giới đã được kiểm chứng qua nhiều plan, và mỗi package có thể trở thành một service.
- Hiểu được *vì sao* cần microservices qua chính những hạn chế của monolith, thay vì chỉ học theo lý thuyết.

**Tiêu cực / đánh đổi**

- Cho đến P23, không có gì ngăn module này import class nội bộ của module khác. Phải tự giữ kỷ luật khi review PR.
- Phase 1–4 dùng chung một database, dễ phát sinh query join chéo giữa các context. Đây là thứ sẽ phải gỡ ra khi tách
  service.
- Chưa scale độc lập từng phần được. Chấp nhận được vì chưa có tải thật.
- Một phần code sẽ phải viết lại khi tách: lời gọi trong cùng tiến trình thành HTTP hoặc sự kiện, transaction chung
  thành saga.

**Việc cần làm tiếp**

- P23: dùng Spring Modulith kiểm tra ranh giới module bằng test, để quy ước trở thành luật.
- P40: viết ADR mới ghi lại thứ tự và cách tách service.

## Khi nào xem lại

- Khi bắt đầu Phase 5 (P40), theo lộ trình.
- Hoặc sớm hơn nếu một module cần scale hay triển khai độc lập rõ rệt, hoặc nếu test ranh giới ở P23 liên tục bị vi
  phạm. Đó là dấu hiệu context đã được chia sai.