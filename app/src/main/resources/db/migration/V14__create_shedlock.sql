-- P33: bảng khoá của ShedLock. Mỗi job MỘT dòng, name là khoá chính.
-- Giành khoá = một câu INSERT … ON CONFLICT (name) DO UPDATE … WHERE lock_until <= now():
-- PostgreSQL bảo đảm chỉ MỘT instance cập nhật được dòng; instance kia nhận 0 dòng → bỏ qua lượt chạy.
-- Dòng không bao giờ bị xoá: nhả khoá chỉ là đặt lại lock_until.
-- timestamp (không tz): ShedLock ghi giờ UTC của DATABASE (usingDbTime), không dùng đồng hồ của từng app.
create table shedlock (
    name       varchar(64)  not null primary key,
    lock_until timestamp    not null,
    locked_at  timestamp    not null,
    locked_by  varchar(255) not null
);