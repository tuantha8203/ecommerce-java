# Quản lý secret

## Secret sống ở đâu

| Môi trường        | Nơi giữ secret             | Ghi chú                                                                                                |
|-------------------|----------------------------|--------------------------------------------------------------------------------------------------------|
| Dev (máy cá nhân) | `.env` ở gốc repo          | Trong `.gitignore`. Mọi service đọc qua `spring.config.import` (chạy từ gốc repo), compose đọc tự động |
| Test              | Không có secret thật       | Testcontainers tự sinh; placeholder dùng giá trị `test-only`                                           |
| CI (P73)          | GitHub Actions secrets     | Ví dụ `LOCALSTACK_AUTH_TOKEN`                                                                          |
| AWS (P85)         | Secrets Manager + IAM role | Pod không chứa access key nào                                                                          |

## Secret của từng service (P40)

| Service         | Biến bắt buộc (`RequiredSecrets.KEYS`)                                                            |
|-----------------|---------------------------------------------------------------------------------------------------|
| app (monolith)  | `POSTGRES_PASSWORD`, `REDIS_PASSWORD`                                                             |
| catalog-service | `CATALOG_MONGO_PASSWORD` (user `catalog`, chỉ có quyền trên database `catalog`), `REDIS_PASSWORD` |

`MONGO_PASSWORD` là mật khẩu user root của container MongoDB: chỉ dùng để quản trị (tạo user, chuyển dữ liệu), **không
service nào dùng**. Mỗi service một user, một database: database-per-service được thực thi bằng quyền.

- `application.yaml`, `docker-compose.yaml`, file realm Keycloak chỉ chứa **tên biến** (`${VAR}`), không có giá trị mặc
  định cho mật khẩu.
  Thiếu biến → app **dừng trước khi tạo bean** (`RequiredSecrets`: "Thiếu secret bắt buộc: [...]"), thay vì lặng lẽ dùng
  mật khẩu dev.
  Lưu ý: chỉ bỏ giá trị mặc định là CHƯA đủ. Binder của Spring Boot giữ nguyên chuỗi `${VAR}` khi không tìm thấy biến,
  và app chỉ hỏng ở lần kết nối đầu với lỗi xác thực.
- `.env.example` **được phép** chứa mật khẩu dev, để `cp .env.example .env` chạy được ngay. Điều kiện: database chỉ mở
  cổng trên
  `127.0.0.1` (xem `ports` trong compose). Token cá nhân (`LOCALSTACK_AUTH_TOKEN`…) vẫn để trống.

## Thiết lập lần đầu

1. `cp .env.example .env`, điền các token cá nhân (`LOCALSTACK_AUTH_TOKEN`…).
2. Cài gitleaks (≥ 8.30): tải từ GitHub Releases, **kiểm tra checksum**, đặt vào `~/.local/bin`.
3. Bật hook: `git config core.hooksPath .githooks`.
4. Volume MongoDB tạo trước P40: chạy `infra/mongo/init-catalog.js` một lần để tạo user `catalog` (lệnh trong ADR-0004 /
   learn note P40).

## Hook pre-commit

`.githooks/pre-commit` chạy `gitleaks git --pre-commit --staged --redact` với `.gitleaks.toml`
(quy tắc mặc định + `dotenv-secret`, miễn riêng `.env.example`). Có secret → commit bị huỷ.
`git commit --no-verify` bỏ qua được hook → CI phải quét lại (P73).

## Thêm một secret mới

1. Thêm tên biến vào `.env.example` (giá trị dev, hoặc để trống nếu là token cá nhân) và `.env` của bạn.
2. Dùng `${TEN_BIEN}` trong `application.yaml` của service cần nó, **không** kèm giá trị mặc định.
3. Thêm tên biến vào `RequiredSecrets.KEYS` **của service đó**, và thêm giá trị `test-only` vào `IntegrationTest` của
   nó.

## Khi một secret bị lộ (đã commit, đã push, đã dán vào chat/log)

1. **Thu hồi ngay** ở nơi cấp (đổi mật khẩu, tạo token mới, vô hiệu token cũ). Đây là bước duy nhất thật sự chặn được
   việc lạm dụng.
2. Cập nhật `.env` và mọi nơi dùng secret đó.
3. Chỉ sau đó mới cân nhắc xoá khỏi lịch sử (`git filter-repo`): việc này không thu hồi được bản người khác đã kéo về.

## Bỏ qua một phát hiện

Thêm **fingerprint** của đúng phát hiện đó vào `.gitleaksignore`, kèm lý do. Không tắt quy tắc, không allowlist cả thư
mục.