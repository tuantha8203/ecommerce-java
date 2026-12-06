# Ecommerce Java

Hệ thống thương mại điện tử viết bằng Java/Spring, đồng thời là lộ trình học software engineering gồm 95 plan.

## Chạy môi trường dev

Yêu cầu: Java 25, Docker (Compose v2).

```bash
cp .env.example .env        # lần đầu; sửa port nếu bị trùng
docker compose up -d        # PostgreSQL 18, MongoDB 8.0, Redis 8
docker compose ps           # đợi tất cả "(healthy)"
./mvnw verify
docker compose up -d --wait # PostgreSQL 18, MongoDB 8.0, Redis 8 — đợi đến khi healthy
```

| Lệnh                               | Tác dụng                                     |
|------------------------------------|----------------------------------------------|
| `docker compose stop`              | Tạm dừng, giữ nguyên container và dữ liệu    |
| `docker compose down`              | Xoá container, **giữ** dữ liệu (volume)      |
| `docker compose down -v`           | Xoá container **và dữ liệu**, làm lại từ đầu |
| `docker compose logs -f <service>` | Xem log của một service                      |

## Tài liệu

- [Spec & lộ trình 95 plan](docs/spec.md)
- [Architecture Decision Records](docs/adr/README.md)
- [Ghi chú học tập theo từng plan](docs/learning/)

## Chạy test

```bash
./mvnw verify
```

Chỉ cần Docker đang chạy. Integration test tự dựng PostgreSQL trong container (Testcontainers),
không cần `docker compose up` hay file `.env`, và không đụng tới database dev.