-- Catalog đã chuyển sang MongoDB (ADR-002) và dữ liệu đã được chép (CatalogMigrationJob).
-- Bước KHÔNG đảo ngược được: chỉ chạy sau khi đã đối chiếu số lượng hai bên.
drop table products;
drop table categories;