-- Bảng đã có dữ liệu: cột NOT NULL bắt buộc phải có DEFAULT để điền cho các dòng cũ
alter table products
    add column created_at timestamptz not null default now();