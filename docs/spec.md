# Ecommerce Java – Spec & Lộ trình Plan

Cập nhật: 2026-12-12 · Tác giả: [tuantha8203](https://github.com/tuantha8203)

## 1. Tổng quan & mục tiêu học

**Ecommerce Java** là một hệ thống thương mại điện tử viết bằng Java/Spring, đi từ modular monolith chạy trên laptop đến
microservices chạy trên Kubernetes (EKS) của AWS. Toàn bộ lộ trình gồm **95 plan trong 12 phase**; mỗi plan dạy đúng
**một** kiến thức và để lại một thay đổi chạy được trong cùng một codebase.

### 1.1 Định danh dự án (GAV)

| Thuộc tính                | Giá trị                                                                                                                                                     |
|---------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Repository                | `https://github.com/tuantha8203/ecommerce-java`                                                                                                             |
| `groupId`                 | `io.github.tuantha8203`                                                                                                                                     |
| `artifactId` (parent POM) | `ecommerce-java`                                                                                                                                            |
| `version`                 | `0.1.0-SNAPSHOT`                                                                                                                                            |
| Base package              | `io.github.tuantha8203.ecommerce`                                                                                                                           |
| Module con (`artifactId`) | `common`, `api-gateway`, `catalog-service`, `cart-service`, `order-service`, `inventory-service`, `payment-service`, `notification-service`, `email-worker` |
| Container image           | `ghcr.io/tuantha8203/ecommerce-java/<module>` (Phase 9), `<account>.dkr.ecr.<region>.amazonaws.com/ecommerce-java/<module>` (Phase 10)                      |
| Helm chart                | `ecommerce-java`                                                                                                                                            |

`groupId` dùng dạng `io.github.<username>` vì đây là namespace Maven Central chấp nhận khi xác minh bằng tài khoản
GitHub, nên sau này có thể publish thư viện `common` mà không phải đổi tên.

```xml
<!-- pom.xml (parent) -->
<groupId>io.github.tuantha8203</groupId>
<artifactId>ecommerce-java</artifactId>
<version>0.1.0-SNAPSHOT</version>
<packaging>pom</packaging>
<name>Ecommerce Java</name>
<url>https://github.com/tuantha8203/ecommerce-java</url>

<modules>
<module>common</module>
<module>catalog-service</module>
<!-- các service còn lại được thêm dần theo từng phase -->
</modules>
```

```java
package io.github.tuantha8203.ecommerce.catalog; // ví dụ package của catalog-service
```

### 1.2 Nguyên tắc của lộ trình

- **1 plan = 1 kiến thức.** Tên plan chính là tên kiến thức. Nếu thấy plan cần thêm kiến thức khác, tách thành plan mới.
- **Plan nhỏ:** khoảng 2–6 giờ làm, kết thúc bằng 1 Pull Request và một ghi chú ngắn "Tôi đã học được gì".
- **Monolith trước, microservices sau.** Bạn sẽ tự cảm nhận vì sao phải tách service, thay vì tách ngay từ đầu.
- **Làm cho chạy, rồi làm cho đúng, rồi làm cho nhanh.** Phase sau luôn cải tiến code của phase trước, không viết lại từ
  đầu.
- **Mỗi plan có Definition of Done (DoD)** kiểm chứng được: test pass, lệnh chạy được, số đo cụ thể.

**Giả định đầu vào:** bạn đã biết Java cơ bản (OOP, collections, exception) và dùng được terminal. Không cần biết trước
Spring, Docker hay AWS.

**Kết quả cuối cùng:** một hệ thống ecommerce chạy trên AWS với CI/CD, giám sát đầy đủ (metrics, logs, traces, alert),
chịu tải được kiểm chứng bằng load test, kèm bộ tài liệu kiến trúc (ADR) bạn có thể đưa vào CV và mang đi phỏng vấn.

## 2. Spec chức năng

Ecommerce Java phục vụ 3 vai trò: **Guest** (xem, tìm sản phẩm), **Customer** (giỏ hàng, đặt hàng, thanh toán, đánh giá)
và **Admin** (quản lý sản phẩm, tồn kho, đơn hàng). Nghiệp vụ được chia thành 7 bounded context; ở Phase 1–4 chúng là
module trong một monolith, từ Phase 5 mỗi context thành một service riêng.

### 2.1 Bounded context

| Context      | Trách nhiệm                                                                                     | Lưu trữ               | Service cuối cùng                       |
|--------------|-------------------------------------------------------------------------------------------------|-----------------------|-----------------------------------------|
| Identity     | Đăng ký, đăng nhập, hồ sơ, địa chỉ, phân quyền                                                  | Keycloak + PostgreSQL | `identity` (Keycloak)                   |
| Catalog      | Sản phẩm, danh mục, thuộc tính động, ảnh, tìm kiếm, đánh giá                                    | MongoDB + S3          | `catalog-service`                       |
| Inventory    | Tồn kho theo SKU, giữ hàng (reservation), nhập kho                                              | PostgreSQL            | `inventory-service`                     |
| Cart         | Giỏ hàng của khách và guest                                                                     | Redis                 | `cart-service`                          |
| Order        | Tạo đơn, vòng đời đơn, điều phối checkout (saga)                                                | PostgreSQL            | `order-service`                         |
| Payment      | Thanh toán qua cổng giả lập, hoàn tiền                                                          | PostgreSQL            | `payment-service`                       |
| Notification | Nhận sự kiện từ Kafka, đẩy lệnh gửi email vào RabbitMQ, email worker gửi email, lưu lịch sử gửi | MongoDB + RabbitMQ    | `notification-service` + `email-worker` |

### 2.2 User stories (MVP)

**Guest**

- Xem danh sách sản phẩm theo danh mục, có phân trang, lọc theo giá và thuộc tính.
- Tìm sản phẩm theo từ khoá.
- Xem chi tiết sản phẩm, ảnh và đánh giá.

**Customer**

- Đăng ký, đăng nhập, quản lý địa chỉ giao hàng.
- Thêm, sửa, xoá sản phẩm trong giỏ; giỏ còn nguyên khi đăng nhập lại.
- Checkout: chọn địa chỉ, phương thức thanh toán, đặt hàng một lần duy nhất dù bấm nhiều lần.
- Theo dõi trạng thái đơn: `PENDING → PAID → SHIPPED → DELIVERED` hoặc `CANCELLED`.
- Huỷ đơn khi chưa giao; nhận email khi đơn đổi trạng thái.
- Viết đánh giá cho sản phẩm đã mua.

**Admin**

- Tạo, sửa, ẩn sản phẩm; tải ảnh sản phẩm.
- Nhập kho, xem tồn kho, cảnh báo sắp hết hàng.
- Xem và cập nhật trạng thái đơn hàng.

### 2.3 Luồng nghiệp vụ quan trọng: Checkout

1. Customer gửi `POST /orders` kèm `Idempotency-Key`.
2. Order tạo đơn ở trạng thái `PENDING`, phát sự kiện `OrderCreated` và (saga orchestration) gửi lệnh `ReserveStock` cho
   Inventory qua outbox, cùng transaction với đơn; API trả về ngay, không chờ kho.
3. Inventory giữ hàng cho cả đơn (all-or-nothing) và trả lời `InventoryReserved`. Hết hàng thì trả lời
   `InventoryRejected` → đơn chuyển `CANCELLED`. Trong lúc chờ Inventory, thanh toán và huỷ đơn trả 409.
4. Customer thanh toán (`POST /orders/{id}/payments`): Order gọi Payment đồng bộ qua cổng giả lập (P48 thêm resilience).
   Thẻ bị từ chối → 402, saga gửi lệnh `ReleaseStock` (cùng transaction ghi lần thanh toán thất bại) → Inventory trả
   hàng (compensation), trả lời `InventoryReleased` → đơn `CANCELLED`.
5. Thanh toán thành công → đơn `PAID`, giỏ hàng được xoá, Notification nhận `OrderPaid` từ Kafka và đẩy lệnh gửi email
   vào RabbitMQ; email worker lấy lệnh và gửi email xác nhận.

### 2.4 Phạm vi

**Trong phạm vi:** toàn bộ user story ở trên, API REST, admin thao tác qua API (Swagger/Postman).

**Ngoài phạm vi:** cổng thanh toán thật (dùng cổng giả lập có thể cấu hình lỗi/chậm), frontend đầy đủ (tuỳ chọn, không
thuộc lộ trình), marketplace nhiều người bán, gợi ý sản phẩm bằng ML, vận chuyển thật.

## 3. Kiến trúc & tech stack

Kiến trúc đích gồm 6 service Spring Boot, một email worker và Keycloak đứng sau một API Gateway, phối hợp bất đồng bộ
qua Kafka (sự kiện nghiệp vụ) và RabbitMQ (hàng đợi gửi email), chạy trên Kubernetes. Từ Phase 1 đến Phase 4, các ranh
giới này vẫn nằm trong một monolith duy nhất.

```mermaid
flowchart TB
    Client["Client<br/>Web / Postman / k6"]

    subgraph K8S["Kubernetes cluster · kind (local) → EKS (AWS)"]
        GW["API Gateway<br/>routing · JWT · rate limit"]
        KC["Keycloak<br/>OAuth2 / OIDC"]
        CAT["Catalog<br/>MongoDB + S3"]
        CART["Cart<br/>Redis"]
        ORD["Order<br/>PostgreSQL"]
        INV["Inventory<br/>PostgreSQL"]
        PAY["Payment<br/>PostgreSQL"]
        KAFKA[["Kafka (Strimzi operator)<br/>order / inventory / payment / catalog events<br/>Outbox → topic → consumer · DLT"]]
        NOTI["Notification<br/>consume Kafka · lịch sử → MongoDB"]
        RMQ[["RabbitMQ<br/>queue email.send · DLX → email.dlq"]]
        WORKER["Email worker<br/>ack thủ công · retry · idempotent"]
        OBS["Observability<br/>OpenTelemetry → Prometheus · Tempo · Loki → Grafana + Alertmanager"]
    end

    SMTP["SMTP<br/>MailHog (local) / Amazon SES (AWS)"]
    AWS["Dịch vụ managed của AWS (Phase 10)<br/>RDS PostgreSQL · MongoDB Atlas / DocumentDB · S3 + CloudFront · ECR · Secrets Manager · Route 53 · SES"]
    Client -->|HTTPS| GW
    GW -->|JWT| KC
    GW -->|REST /api/v1| CAT
    GW -->|REST /api/v1| CART
    GW -->|REST /api/v1| ORD
    GW -->|REST /api/v1| INV
    CAT <--> KAFKA
    CART <--> KAFKA
    ORD <--> KAFKA
    INV <--> KAFKA
    PAY <--> KAFKA
    KAFKA --> NOTI
    NOTI -->|SendEmailCommand| RMQ
    RMQ --> WORKER
    WORKER --> SMTP
    K8S -.->|Phase 10| AWS
```

Client chỉ nói chuyện với Gateway; lời gọi đồng bộ đi một chiều từ Gateway xuống service, các bước checkout giữa service
đi qua Kafka, còn email đi riêng qua RabbitMQ để SMTP chậm hay lỗi không ảnh hưởng luồng đặt hàng.

### Tech stack

| Hạng mục             | Công nghệ                                                                                                                         | Học ở phase    |
|----------------------|-----------------------------------------------------------------------------------------------------------------------------------|----------------|
| Ngôn ngữ & framework | Java 25 (LTS), Spring Boot bản ổn định mới nhất, Spring Data, Spring Security, Spring Cloud Gateway, Spring Modulith, Spring AMQP | 0–5            |
| Build                | Maven multi-module (`io.github.tuantha8203:ecommerce-java`)                                                                       | 0              |
| CSDL quan hệ         | PostgreSQL, Flyway                                                                                                                | 1              |
| NoSQL                | MongoDB                                                                                                                           | 1              |
| Cache & store tạm    | Redis                                                                                                                             | 3              |
| Event streaming      | Apache Kafka, Schema Registry                                                                                                     | 5              |
| Message queue        | RabbitMQ (hàng đợi gửi email, retry, dead-letter)                                                                                 | 5              |
| Email                | MailHog (local), Amazon SES (AWS)                                                                                                 | 5, 10          |
| Identity             | Keycloak (OAuth2 / OIDC)                                                                                                          | 4              |
| Resilience           | Resilience4j                                                                                                                      | 5              |
| Kiểm thử             | JUnit 5, Mockito, Testcontainers, WireMock, ArchUnit, Spring Cloud Contract, k6                                                   | 0, 1, 2, 5, 11 |
| Container            | Docker, Docker Compose                                                                                                            | 0, 6           |
| Orchestration        | Kubernetes (kind → EKS), Helm, Strimzi, RabbitMQ Cluster Operator                                                                 | 8, 10          |
| Observability        | Micrometer, OpenTelemetry, Prometheus, Grafana, Tempo, Loki, Alertmanager                                                         | 7              |
| CI/CD                | GitHub Actions, SonarQube, Trivy, Argo CD                                                                                         | 9              |
| Cloud & IaC          | AWS (IAM, VPC, EKS, ECR, RDS, S3, CloudFront, Route 53, ACM, Secrets Manager, SES), Terraform                                     | 10             |

## 4. Mô hình dữ liệu, API và yêu cầu phi chức năng

Mỗi service sở hữu dữ liệu của riêng nó (database-per-service); service khác chỉ đọc qua API hoặc qua sự kiện, không bao
giờ query thẳng vào DB của nhau.

### 4.1 Dữ liệu chính

| Service      | Bảng / collection                                                                             | Trường quan trọng                                                      | Vì sao chọn DB này                                                                         |
|--------------|-----------------------------------------------------------------------------------------------|------------------------------------------------------------------------|--------------------------------------------------------------------------------------------|
| catalog      | `products`, `categories`, `reviews`                                                           | `sku`, `name`, `price`, `attributes` (động theo loại hàng), `images[]` | Thuộc tính mỗi loại hàng khác nhau → document linh hoạt                                    |
| inventory    | `stock_items`, `reservations`                                                                 | `sku`, `available`, `reserved`, `version`                              | Cần transaction và khoá để không bán quá số lượng                                          |
| cart         | `cart:{userId}` (Redis hash)                                                                  | `sku → quantity`, TTL                                                  | Đọc/ghi rất nhiều, dữ liệu tạm thời                                                        |
| order        | `orders`, `order_items`, `outbox`, `checkout_saga`; read model `order_history` (MongoDB, P49) | `status`, `total`, `idempotency_key`, `checkout_saga.state`            | Tiền bạc cần ACID, quan hệ rõ ràng; lịch sử đơn đọc từ bản chụp phẳng trong MongoDB (CQRS) |
| payment      | `payments`, `outbox`                                                                          | `order_id`, `amount`, `status`, `provider_ref`                         | ACID, audit được                                                                           |
| notification | `notifications`                                                                               | `type`, `recipient`, `payload`, `sent_at`                              | Log ghi nhiều, schema thay đổi theo loại thông báo                                         |

### 4.2 API chính (qua API Gateway, tiền tố `/api/v1`)

| Method              | Endpoint                                          | Quyền                      |
|---------------------|---------------------------------------------------|----------------------------|
| GET                 | `/products?category=&minPrice=&maxPrice=&cursor=` | public                     |
| GET                 | `/products/{id}`                                  | public                     |
| GET                 | `/products/search?q=`                             | public                     |
| POST / PUT / DELETE | `/admin/products/...`                             | ADMIN                      |
| POST                | `/admin/products/{id}/images`                     | ADMIN                      |
| PUT                 | `/admin/inventory/{sku}`                          | ADMIN                      |
| GET / PUT / DELETE  | `/cart/items/...`                                 | CUSTOMER                   |
| POST                | `/orders` (header `Idempotency-Key`)              | CUSTOMER                   |
| GET                 | `/orders`, `/orders/{id}`                         | CUSTOMER (của mình), ADMIN |
| POST                | `/orders/{id}/cancel`                             | CUSTOMER, ADMIN            |
| POST                | `/products/{id}/reviews`                          | CUSTOMER đã mua            |

Lỗi trả về theo chuẩn Problem Details (`application/problem+json`).

### 4.3 Messaging: Kafka và RabbitMQ

| Topic                                                                                            | Producer                  | Consumer                                                  |
|--------------------------------------------------------------------------------------------------|---------------------------|-----------------------------------------------------------|
| `order.events` (`OrderCreated`, `OrderPaid`, `OrderCancelled`, `OrderShipped`, `OrderDelivered`) | order                     | notification, analytics, order-history (read model), cart |
| `inventory.commands` (`ReserveStock`, `ReleaseStock`)                                            | order (orchestrator)      | inventory                                                 |
| `inventory.events` (`InventoryReserved`, `InventoryRejected`, `InventoryReleased`)               | inventory                 | order                                                     |
| `payment.events` (`PaymentSucceeded`, `PaymentFailed`), chưa dùng: P47 gọi payment đồng bộ       | payment                   | order                                                     |
| `catalog.events` (`ProductUpdated`)                                                              | catalog                   | cart (cập nhật giá hiển thị)                              |
| `*-dlt` (vd. `order.events-dlt`, tên mặc định của Spring Kafka)                                  | Kafka (sau khi retry hết) | người vận hành                                            |

Checkout là saga orchestration (P47): order gửi lệnh qua topic `*.commands` của bên tham gia, bên tham gia trả lời qua
`*.events` của mình; key luôn là `orderId`. Mỗi bên giữ bản sao riêng của hợp đồng JSON, không chung class Java.

**RabbitMQ – hàng đợi gửi email.** Kafka giữ luồng sự kiện nghiệp vụ để nhiều consumer cùng đọc và đọc lại được;
RabbitMQ làm hàng đợi công việc gửi email: mỗi email chỉ một worker xử lý, có retry và dead-letter.

| Thành phần           | Tên                                                | Vai trò                                                    |
|----------------------|----------------------------------------------------|------------------------------------------------------------|
| Exchange             | `notification.direct` (direct)                     | Nhận lệnh gửi email từ `notification-service`              |
| Queue                | `email.send` (durable, prefetch 10)                | `email-worker` lấy lệnh, ack thủ công sau khi gửi xong     |
| Queue                | `email.retry` (TTL 30 giây)                        | Giữ message lỗi 30 giây rồi trả về `email.send` để thử lại |
| Dead-letter exchange | `email.dlx`                                        | Nhận message bị từ chối sau khi hết lượt retry             |
| Queue                | `email.dlq`                                        | Email lỗi 3 lần, chờ người vận hành xử lý                  |
| Message              | `SendEmailCommand {emailId, to, template, params}` | `emailId` giúp worker bỏ qua email bị gửi trùng            |

### 4.4 Yêu cầu phi chức năng (mục tiêu để đo ở Phase 11)

| Yêu cầu             | Mục tiêu                                                                                       |
|---------------------|------------------------------------------------------------------------------------------------|
| Độ trễ đọc sản phẩm | p95 < 200 ms ở 200 request/giây                                                                |
| Độ trễ checkout     | p95 < 800 ms (đến lúc đơn ở `PENDING`)                                                         |
| Tính đúng đắn       | 0 đơn bị bán quá tồn kho; 0 đơn trùng khi gửi lại cùng `Idempotency-Key`                       |
| Gửi email           | Email xác nhận gửi trong 1 phút sau `OrderPaid`; SMTP lỗi không làm mất email, không gửi trùng |
| Độ sẵn sàng         | SLO 99,5% request thành công mỗi 30 ngày                                                       |
| Chịu lỗi            | Payment sập 5 phút thì catalog và cart vẫn chạy; đơn tự xử lý tiếp khi payment lên lại         |
| Bảo mật             | Mọi API ghi đều cần JWT; không có secret trong Git; image không có lỗ hổng mức CRITICAL        |
| Quan sát            | Mọi request có trace ID xuyên suốt các service và xuất hiện trong log                          |
| Khôi phục           | RPO ≤ 15 phút, RTO ≤ 1 giờ cho database                                                        |
| Kiểm thử            | Coverage ≥ 70% ở domain/service layer; CI dưới 10 phút                                         |

## 5. Lộ trình plan

Lộ trình có 95 plan, chia 12 phase; làm theo thứ tự vì plan sau dùng code của plan trước. Cột "Xong khi" là Definition
of Done: chưa đạt thì chưa sang plan kế.

1. **Phase 0 – Nền móng** (P01–P06): repo, build, Spring cơ bản, test, môi trường dev.
2. **Phase 1 – REST API & dữ liệu** (P07–P20): monolith có API Catalog/Order chạy trên PostgreSQL và MongoDB.
3. **Phase 2 – Kiến trúc code** (P21–P23): hexagonal, DDD, ranh giới module.
4. **Phase 3 – Nghiệp vụ cốt lõi** (P24–P34): giỏ hàng, tồn kho, đơn hàng, thanh toán chạy đúng khi có tranh chấp.
5. **Phase 4 – Bảo mật** (P35–P39): đăng nhập, phân quyền, OWASP.
6. **Phase 5 – Microservices & messaging** (P40–P53): tách service, Kafka, saga, RabbitMQ cho email.
7. **Phase 6 – Docker chuyên sâu** (P54–P56): image tối ưu, cả hệ thống chạy một lệnh.
8. **Phase 7 – Observability** (P57–P63): log, metrics, trace, alert.
9. **Phase 8 – Kubernetes** (P64–P72): chạy toàn bộ trên cluster local.
10. **Phase 9 – CI/CD** (P73–P77): push code là tự test, tự deploy.
11. **Phase 10 – AWS** (P78–P88): lên cloud bằng Terraform.
12. **Phase 11 – Sẵn sàng production** (P89–P95): đo tải, tuning, sự cố, khôi phục.

### Phase 0 – Nền móng

| #   | Kiến thức                          | Làm gì trong dự án                                                                                                    | Xong khi                                                              |
|-----|------------------------------------|-----------------------------------------------------------------------------------------------------------------------|-----------------------------------------------------------------------|
| P01 | Git workflow                       | Tạo repo `tuantha8203/ecommerce-java`, quy ước nhánh `main` + `feature/*`, Conventional Commits, PR template          | PR đầu tiên được merge qua checklist review                           |
| P02 | Build tool (Maven multi-module)    | Parent POM `io.github.tuantha8203:ecommerce-java`, module `common` và `app`, quản lý version tập trung                | `mvn verify` build mọi module từ máy sạch                             |
| P03 | Dependency Injection & IoC         | App Spring Boot đầu tiên (package `io.github.tuantha8203.ecommerce`); đổi implementation của một bean theo `@Profile` | Giải thích được bean lifecycle; test chứng minh bean đổi theo profile |
| P04 | Unit test (JUnit 5 + Mockito)      | Test cho service tính giá giỏ hàng, mock repository                                                                   | Test chạy trong `mvn test`, có cả case lỗi                            |
| P05 | Môi trường dev bằng Docker Compose | Compose chạy PostgreSQL, MongoDB, Redis                                                                               | `docker compose up` một lệnh, app kết nối được cả 3                   |
| P06 | Architecture Decision Record       | Viết ADR-001 "Bắt đầu bằng modular monolith"                                                                          | `docs/adr/` có ADR theo mẫu: bối cảnh, quyết định, hệ quả             |

### Phase 1 – REST API & dữ liệu

| #   | Kiến thức                         | Làm gì trong dự án                                                 | Xong khi                                               |
|-----|-----------------------------------|--------------------------------------------------------------------|--------------------------------------------------------|
| P07 | Thiết kế REST API                 | CRUD sản phẩm (lưu tạm in-memory), versioning `/api/v1`            | 5 endpoint trả đúng status code (200/201/204/404)      |
| P08 | Validation                        | Bean Validation cho DTO, custom validator cho SKU                  | Request sai trả 400 kèm danh sách field lỗi            |
| P09 | Xử lý lỗi tập trung               | `@RestControllerAdvice` + Problem Details                          | Mọi lỗi cùng một định dạng, không lộ stack trace       |
| P10 | Tài liệu API (OpenAPI)            | springdoc, mô tả request/response mẫu                              | Swagger UI gọi thử được mọi endpoint                   |
| P11 | ORM với JPA/Hibernate             | Entity `Product`, `Category` (quan hệ n-1) trên PostgreSQL         | CRUD lưu DB thật; giải thích được persistence context  |
| P12 | Database migration (Flyway)       | Script `V1__init.sql`, `V2__...`; `ddl-auto=validate`              | Xoá DB, khởi động app thì schema tự dựng lại           |
| P13 | Integration test (Testcontainers) | Test repository và API với PostgreSQL thật trong container         | `mvn verify` chạy trên máy chỉ có Docker               |
| P14 | Transaction                       | Tạo đơn ghi `orders` + `order_items`; thử propagation và isolation | Test chứng minh lỗi giữa chừng thì rollback sạch       |
| P15 | Phân trang & lọc                  | Seed 100.000 sản phẩm; so sánh offset với cursor (keyset)          | Trang 1.000 bằng cursor nhanh hơn offset, có số đo     |
| P16 | Vấn đề N+1                        | Bật SQL log ở danh sách đơn, sửa bằng fetch join/`@EntityGraph`    | Số query từ N+1 về 1–2, có test đếm query              |
| P17 | Index & tối ưu query              | `EXPLAIN ANALYZE` query lọc giá, thêm composite index              | Từ Seq Scan sang Index Scan, ghi số đo trước/sau       |
| P18 | Mô hình hoá document (MongoDB)    | Chuyển Catalog sang MongoDB, thuộc tính động, embed vs reference   | ADR-002 giải thích lý do; API không đổi contract       |
| P19 | Aggregation pipeline (MongoDB)    | Đếm sản phẩm theo brand/khoảng giá, điểm đánh giá trung bình       | Endpoint facets trả kết quả đúng với dữ liệu seed      |
| P20 | Full-text search                  | Text index trên `name`, `description` có trọng số                  | `/products/search?q=` xếp hạng đúng theo mức liên quan |

### Phase 2 – Kiến trúc code

| #   | Kiến thức                          | Làm gì trong dự án                                          | Xong khi                                                  |
|-----|------------------------------------|-------------------------------------------------------------|-----------------------------------------------------------|
| P21 | Hexagonal architecture             | Tách module Order thành domain, ports, adapters             | Domain không import Spring; ArchUnit test chặn vi phạm    |
| P22 | DDD tactical                       | `Order` aggregate, value object `Money`, bất biến nghiệp vụ | Không thể tạo `Order` sai trạng thái từ bên ngoài         |
| P23 | Ranh giới module (Spring Modulith) | Khai báo module catalog/inventory/cart/order/payment        | Test Modulith pass; module chỉ gọi nhau qua API công khai |

### Phase 3 – Nghiệp vụ cốt lõi

| #   | Kiến thức                     | Làm gì trong dự án                                                          | Xong khi                                                   |
|-----|-------------------------------|-----------------------------------------------------------------------------|------------------------------------------------------------|
| P24 | Caching (cache-aside)         | Redis cache cho chi tiết sản phẩm, xoá cache khi cập nhật                   | Đo được hit ratio; sửa giá xong đọc lại thấy giá mới       |
| P25 | Cấu trúc dữ liệu Redis        | Giỏ hàng bằng Redis hash, TTL 30 ngày                                       | Thêm/sửa/xoá item hoạt động; giỏ tự hết hạn                |
| P26 | Optimistic locking            | `@Version` trên tồn kho để chống bán quá số lượng                           | 50 luồng mua 10 sản phẩm → đúng 10 lượt thành công         |
| P27 | Pessimistic locking           | `SELECT ... FOR UPDATE`, so sánh với P26                                    | Bảng so sánh throughput và lỗi trong ADR-003               |
| P28 | Idempotency                   | Header `Idempotency-Key` cho `POST /orders`                                 | Gửi 5 lần cùng key → chỉ 1 đơn được tạo                    |
| P29 | State machine                 | Vòng đời đơn `PENDING → PAID → SHIPPED → DELIVERED / CANCELLED`             | Chuyển trạng thái sai bị từ chối; test đủ mọi transition   |
| P30 | Strategy pattern              | Phương thức thanh toán (COD, thẻ giả lập) và khuyến mãi                     | Thêm phương thức mới mà không sửa class cũ                 |
| P31 | Domain event trong process    | `ApplicationEvent` + `@TransactionalEventListener`                          | Đặt hàng commit xong mới gửi email; rollback thì không gửi |
| P32 | Concurrency & virtual threads | `CompletableFuture`, so sánh platform thread với virtual thread khi gọi I/O | Benchmark nhỏ có số liệu và kết luận                       |
| P33 | Background job an toàn        | `@Scheduled` + ShedLock giải phóng hàng giữ quá 15 phút                     | Chạy 2 instance, job chỉ chạy ở 1 nơi                      |
| P34 | Object storage                | Upload ảnh sản phẩm lên S3 (LocalStack) bằng presigned URL                  | Client upload thẳng lên S3, app chỉ lưu URL                |

### Phase 4 – Bảo mật

| #   | Kiến thức              | Làm gì trong dự án                                                 | Xong khi                                                       |
|-----|------------------------|--------------------------------------------------------------------|----------------------------------------------------------------|
| P35 | Spring Security cơ bản | Filter chain, phân biệt authentication và authorization            | Vẽ lại được luồng filter; API admin bị chặn khi chưa đăng nhập |
| P36 | OAuth2 / OIDC + JWT    | Keycloak làm identity provider, app là resource server             | Lấy token từ Keycloak gọi API được; token hết hạn → 401        |
| P37 | Phân quyền (RBAC)      | Vai trò ADMIN/CUSTOMER, method security, chỉ xem được đơn của mình | Test truy cập đơn người khác trả 403 (chống IDOR)              |
| P38 | OWASP Top 10           | CORS, security headers, kiểm tra SQL/NoSQL injection               | OWASP ZAP baseline scan không còn lỗi High                     |
| P39 | Quản lý secret         | Tách secret ra biến môi trường, thêm gitleaks vào pre-commit       | Repo không còn secret; commit có secret bị chặn                |

### Phase 5 – Microservices & messaging

| #   | Kiến thức                    | Làm gì trong dự án                                                                                                                | Xong khi                                                                                                  |
|-----|------------------------------|-----------------------------------------------------------------------------------------------------------------------------------|-----------------------------------------------------------------------------------------------------------|
| P40 | Tách service (Strangler Fig) | Tách `catalog-service` trước, database-per-service                                                                                | Monolith gọi catalog qua HTTP; hai bên không chung DB                                                     |
| P41 | Giao tiếp đồng bộ            | `RestClient` / HTTP interface có timeout, test bằng WireMock                                                                      | Service phụ thuộc chậm → lỗi timeout rõ ràng, không treo                                                  |
| P42 | API Gateway                  | Spring Cloud Gateway: routing, kiểm tra JWT tại cổng                                                                              | Client chỉ biết một địa chỉ duy nhất                                                                      |
| P43 | Rate limiting                | Token bucket trên Redis tại gateway                                                                                               | Vượt 20 request/giây → 429                                                                                |
| P44 | Kafka cơ bản                 | Topic, partition, consumer group, key để giữ thứ tự theo `orderId`                                                                | `OrderCreated` được 2 consumer group nhận độc lập                                                         |
| P45 | Kafka reliability            | Retry, Dead Letter Topic, idempotent consumer                                                                                     | Message lỗi vào DLT sau 3 lần; message trùng không xử lý 2 lần                                            |
| P46 | Transactional Outbox         | Bảng `outbox` + relay đẩy sự kiện lên Kafka                                                                                       | Kill app giữa chừng không mất sự kiện nào                                                                 |
| P47 | Saga (orchestration)         | Checkout qua order → inventory → payment có compensation                                                                          | Payment lỗi → hàng trả về kho, đơn `CANCELLED`                                                            |
| P48 | Resilience (Resilience4j)    | Timeout, retry, circuit breaker, bulkhead cho lời gọi payment                                                                     | Payment chậm 10 giây → circuit mở, API trả lỗi nhanh                                                      |
| P49 | CQRS                         | Read model lịch sử đơn trong MongoDB, cập nhật từ sự kiện                                                                         | Đo được độ trễ eventual consistency                                                                       |
| P50 | Contract testing             | Spring Cloud Contract giữa order và payment                                                                                       | Đổi field ở producer làm test của consumer fail                                                           |
| P51 | Tiến hoá schema sự kiện      | Versioning sự kiện (Avro + Schema Registry)                                                                                       | Thêm field mới mà consumer cũ vẫn chạy                                                                    |
| P52 | Message queue (RabbitMQ)     | Exchange, queue, binding; `notification-service` đẩy `SendEmailCommand`, `email-worker` consume với ack thủ công, gửi qua MailHog | Tắt worker thì email nằm chờ trong queue, bật lại thì MailHog nhận đủ; ADR-004 so sánh Kafka với RabbitMQ |
| P53 | RabbitMQ reliability         | Durable queue, persistent message, publisher confirms, retry bằng TTL + dead-letter exchange                                      | SMTP lỗi → thử lại 3 lần rồi vào `email.dlq`; restart broker không mất email, không gửi trùng             |

### Phase 6 – Docker chuyên sâu

| #   | Kiến thức                  | Làm gì trong dự án                                                                                      | Xong khi                                                                   |
|-----|----------------------------|---------------------------------------------------------------------------------------------------------|----------------------------------------------------------------------------|
| P54 | Dockerfile tối ưu          | Multi-stage build, layered jar, chạy bằng user non-root                                                 | Image mỗi service < 250 MB; rebuild khi chỉ sửa code nhanh nhờ cache layer |
| P55 | Docker networking & volume | Compose toàn bộ service, email worker và hạ tầng (Kafka, RabbitMQ, MailHog…), healthcheck, `depends_on` | Cả hệ thống chạy bằng một lệnh, dữ liệu còn sau khi restart                |
| P56 | JVM trong container        | Giới hạn memory, `MaxRAMPercentage`, quan sát OOMKilled                                                 | Giải thích được vì sao container bị kill và sửa được cấu hình              |

### Phase 7 – Observability

| #   | Kiến thức                           | Làm gì trong dự án                                                                     | Xong khi                                                        |
|-----|-------------------------------------|----------------------------------------------------------------------------------------|-----------------------------------------------------------------|
| P57 | Structured logging                  | Log JSON, correlation ID qua MDC, quy ước log level                                    | Lọc được toàn bộ log của 1 request bằng một ID                  |
| P58 | Health check (Actuator)             | Endpoint liveness/readiness, health tuỳ chỉnh cho Kafka và RabbitMQ                    | DB chết → readiness `DOWN`, liveness vẫn `UP`                   |
| P59 | Metrics (Micrometer + Prometheus)   | Metric RED cho API, metric nghiệp vụ `orders_created_total`, độ dài queue `email.send` | Prometheus scrape được mọi service và RabbitMQ                  |
| P60 | Dashboard (Grafana)                 | Dashboard RED theo service + dashboard nghiệp vụ + dashboard hàng đợi                  | Nhìn dashboard biết service nào đang chậm, queue nào đang dồn   |
| P61 | Distributed tracing (OpenTelemetry) | Trace xuyên HTTP, Kafka và RabbitMQ, xem trên Tempo/Jaeger                             | Một lần checkout hiện thành 1 trace từ gateway đến email worker |
| P62 | Log aggregation (Loki)              | Gom log mọi service, nhảy từ trace sang log                                            | Tìm log theo `traceId` trên Grafana trong vài giây              |
| P63 | SLO, SLI & alerting                 | Định nghĩa SLO 99,5%, alert theo burn rate, alert khi `email.dlq` có message           | Tắt payment hoặc SMTP → nhận alert trong 5 phút                 |

### Phase 8 – Kubernetes

| #   | Kiến thức                      | Làm gì trong dự án                                                 | Xong khi                                                       |
|-----|--------------------------------|--------------------------------------------------------------------|----------------------------------------------------------------|
| P64 | Pod, Deployment, Service       | Deploy catalog-service lên cluster local (kind)                    | Gọi được API qua Service; xoá pod thì pod mới tự lên           |
| P65 | ConfigMap & Secret             | Tách cấu hình và mật khẩu DB ra khỏi image                         | Đổi cấu hình không cần build lại image                         |
| P66 | Probes & resources             | Liveness/readiness/startup probe, requests/limits                  | Pod chưa sẵn sàng không nhận traffic; hiểu QoS class           |
| P67 | Ingress                        | Ingress controller, route `/api` tới gateway                       | Truy cập hệ thống qua một domain local                         |
| P68 | StatefulSet & PersistentVolume | Chạy PostgreSQL trong cluster cho môi trường dev                   | Xoá pod DB, dữ liệu vẫn còn                                    |
| P69 | Helm                           | Đóng gói thành chart `ecommerce-java`, values theo môi trường      | `helm install` dựng toàn bộ hệ thống                           |
| P70 | Autoscaling (HPA)              | Scale catalog-service theo CPU                                     | Bắn tải thì số pod tăng, hết tải thì giảm                      |
| P71 | Chiến lược deploy              | Rolling update, rollback, canary đơn giản                          | Deploy bản lỗi rồi rollback mà không downtime                  |
| P72 | Operator pattern               | Chạy Kafka bằng Strimzi và RabbitMQ bằng RabbitMQ Cluster Operator | Kafka và RabbitMQ được khai báo bằng YAML, operator tự quản lý |

### Phase 9 – CI/CD

| #   | Kiến thức              | Làm gì trong dự án                                                                                    | Xong khi                                              |
|-----|------------------------|-------------------------------------------------------------------------------------------------------|-------------------------------------------------------|
| P73 | Continuous Integration | GitHub Actions: build, test, cache Maven, build & push image lên `ghcr.io/tuantha8203/ecommerce-java` | Mỗi PR có kết quả CI trong dưới 10 phút               |
| P74 | Quality gate           | SonarQube/SonarCloud, Spotless format, ngưỡng coverage                                                | PR giảm coverage hoặc có bug mới bị chặn merge        |
| P75 | Supply chain security  | Trivy scan image, Dependabot, sinh SBOM                                                               | Image có lỗ hổng CRITICAL thì pipeline fail           |
| P76 | GitOps (Argo CD)       | Repo cấu hình riêng, Argo CD tự đồng bộ cluster                                                       | Merge vào repo cấu hình → cluster tự cập nhật         |
| P77 | Quản lý môi trường     | dev → staging → prod bằng values/overlay riêng, promotion qua PR                                      | Cùng một image đi qua 3 môi trường, chỉ khác cấu hình |

### Phase 10 – AWS

EKS, NAT Gateway và RDS tính phí theo giờ: dựng, học xong thì `terraform destroy` trong ngày, và đặt budget alert từ
P78.

| #   | Kiến thức                           | Làm gì trong dự án                                                                 | Xong khi                                                |
|-----|-------------------------------------|------------------------------------------------------------------------------------|---------------------------------------------------------|
| P78 | Nền tảng tài khoản & IAM            | MFA cho root, IAM Identity Center, least privilege, budget alert                   | Không dùng root nữa; nhận email khi chi phí vượt ngưỡng |
| P79 | Infrastructure as Code (Terraform)  | State trên S3 backend, chia module                                                 | `terraform plan` sạch, hạ tầng dựng lại được từ đầu     |
| P80 | Mạng VPC                            | Public/private subnet trên 2 AZ, NAT, security group                               | DB nằm trong private subnet, không truy cập từ internet |
| P81 | Managed Kubernetes (EKS)            | Dựng EKS, đẩy image lên ECR (`ecommerce-java/<module>`), deploy Helm chart         | Ecommerce Java chạy trên EKS giống hệt cluster local    |
| P82 | Managed SQL (RDS PostgreSQL)        | RDS Multi-AZ, backup tự động, parameter group                                      | Service kết nối RDS; failover thử nghiệm thành công     |
| P83 | Managed NoSQL                       | MongoDB Atlas trên AWS hoặc Amazon DocumentDB, so sánh độ tương thích              | ADR chọn phương án; catalog chạy trên DB managed        |
| P84 | CDN (S3 + CloudFront)               | Ảnh sản phẩm phục vụ qua CloudFront                                                | Ảnh tải qua CDN, bucket không public                    |
| P85 | Workload identity & Secrets Manager | IRSA hoặc EKS Pod Identity, External Secrets lấy secret                            | Pod không chứa access key nào; secret xoay vòng được    |
| P86 | Load balancer, DNS & TLS            | AWS Load Balancer Controller, Route 53, chứng chỉ ACM                              | Truy cập bằng HTTPS qua domain thật                     |
| P87 | Gửi email thật (Amazon SES)         | `email-worker` chuyển từ MailHog sang SES, xác minh domain, SPF/DKIM, xử lý bounce | Email xác nhận đơn vào inbox thật, không vào spam       |
| P88 | Quản lý chi phí (FinOps)            | Tag tài nguyên, Cost Explorer, lịch tắt môi trường dev                             | Báo cáo chi phí theo service; biết khoản nào đắt nhất   |

### Phase 11 – Sẵn sàng production

| #   | Kiến thức                  | Làm gì trong dự án                                           | Xong khi                                                               |
|-----|----------------------------|--------------------------------------------------------------|------------------------------------------------------------------------|
| P89 | Load testing (k6)          | Kịch bản xem hàng → thêm giỏ → checkout                      | Báo cáo p95 so với mục tiêu ở mục 4.4, chỉ ra điểm nghẽn               |
| P90 | JVM profiling & GC         | Java Flight Recorder, đọc GC log, sửa một điểm nóng          | Có flame graph trước/sau và mức cải thiện                              |
| P91 | Connection pool            | Tuning HikariCP theo số pod và giới hạn kết nối của DB       | Không còn lỗi hết connection khi tải cao                               |
| P92 | Backup & disaster recovery | Point-in-time recovery cho RDS, diễn tập khôi phục           | Khôi phục thành công trong RTO ≤ 1 giờ, RPO ≤ 15 phút                  |
| P93 | Chaos engineering          | Kill pod, chèn độ trễ mạng bằng Chaos Mesh/Toxiproxy         | Hệ thống vẫn đạt SLO trong các kịch bản đã chọn                        |
| P94 | Xử lý sự cố & postmortem   | Runbook cho 3 alert chính, postmortem không đổ lỗi           | Có runbook và 1 postmortem cho sự cố giả lập                           |
| P95 | System design review       | Vẽ lại kiến trúc cuối, liệt kê trade-off, chuẩn bị trình bày | Trình bày được hệ thống trong 15 phút như buổi phỏng vấn system design |

## 6. Cách học theo từng plan

Mỗi plan đi qua cùng một vòng 5 bước và kết thúc bằng một PR; nhịp 3–4 plan mỗi tuần thì xong lộ trình trong khoảng 6–7
tháng.

1. **Đọc khái niệm (30–60 phút):** tài liệu chính thức (Spring, PostgreSQL, Kubernetes, AWS) trước, blog sau.
2. **Tạo nhánh** `plan/P26-optimistic-locking`.
3. **Làm đúng phần việc trong bảng**, không làm thêm kiến thức của plan khác.
4. **Chứng minh DoD** bằng test, lệnh hoặc số đo, dán bằng chứng vào mô tả PR.
5. **Viết ghi chú học tập** vào `docs/learning/P26.md` theo mẫu dưới, rồi merge.

```markdown
# P26 – Optimistic locking

## Kiến thức trong 3 câu

...

## Đã làm gì trong Ecommerce Java

...

## Bằng chứng DoD

(test, lệnh, số đo, ảnh chụp)

## Khi nào KHÔNG nên dùng

...

## Câu hỏi phỏng vấn tự trả lời

1. ...
2. ...
```

**Quy tắc giữ plan nhỏ**

- Làm quá 6 giờ mà chưa xong → tách plan, ghi phần còn lại thành plan mới (ví dụ P26a).
- Gặp kiến thức lạ ngoài plan → ghi vào `docs/backlog.md`, không làm ngay.
- Có thể đảo thứ tự bên trong một phase, nhưng không nhảy phase: Phase 5 cần Phase 3, Phase 10 cần Phase 8 và 9.
- Hết mỗi phase, dành một buổi ôn lại: đọc lại ghi chú các plan và cập nhật sơ đồ kiến trúc.

**Theo dõi tiến độ:** dùng GitHub Projects trên repo `tuantha8203/ecommerce-java` với mỗi plan là một issue (P01–P95),
cột Todo / Doing / Done.