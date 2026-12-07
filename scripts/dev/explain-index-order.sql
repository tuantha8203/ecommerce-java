-- Thử index với thứ tự cột NGƯỢC LẠI, trong một transaction rồi ROLLBACK.
-- PostgreSQL rollback được cả DDL: database quay về đúng như trước khi chạy script.
begin;

drop index ix_products_category_id_price;
create index ix_tmp_price_category on products (price, category_id);
analyze products;

\echo '=== (price, category_id) — Q2: danh mục 1 + khoảng giá ==='
explain (analyze, buffers)
select count(*) from products where category_id = 1 and price between 100000 and 120000;

\echo '=== (price, category_id) — Q4: chỉ danh mục ==='
explain (analyze, buffers)
select count(*) from products where category_id = 1;

rollback;

\echo '=== Sau ROLLBACK: index thật vẫn còn ==='
select indexname from pg_indexes where tablename = 'products' order by indexname;