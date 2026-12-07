-- Đo các câu lọc sản phẩm. Chạy TRƯỚC và SAU khi thêm index, so sánh từng khối.
-- VACUUM cập nhật visibility map để Index Only Scan không phải ghé bảng; ANALYZE cập nhật thống kê.
vacuum (analyze) products;

\echo '=== Q1: danh mục 1 + giá 100.000–120.000, 20 dòng đầu theo id (dữ liệu của GET /products?categoryId=1&minPrice=100000&maxPrice=120000) ==='
explain (analyze, buffers)
select * from products where category_id = 1 and price between 100000 and 120000 order by id limit 20;

\echo '=== Q2: COUNT cùng bộ lọc (totalElements của cùng request) ==='
explain (analyze, buffers)
select count(*) from products where category_id = 1 and price between 100000 and 120000;

\echo '=== Q3: chỉ lọc giá (không có danh mục) ==='
explain (analyze, buffers)
select count(*) from products where price between 100000 and 120000;

\echo '=== Q4: chỉ lọc danh mục ==='
explain (analyze, buffers)
select count(*) from products where category_id = 1;

\echo '=== Kích thước bảng và các index ==='
select pg_size_pretty(pg_relation_size('products')) as table_size;
select indexname,
       pg_size_pretty(pg_relation_size(format('%I', indexname)::regclass)) as size,
       indexdef
from pg_indexes where tablename = 'products' order by indexname;