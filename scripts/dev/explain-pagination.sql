-- So sánh offset và keyset ở trang 1.000 (bỏ qua 20.000 dòng) và trang cuối.
\timing on

select id as cursor_p1000 from products order by id offset 19999 limit 1 \gset
select id as cursor_last  from products order by id offset 99979 limit 1 \gset
\echo '--- cursor trang 1000:' :cursor_p1000 '  cursor trang cuối:' :cursor_last

\echo '=== OFFSET trang 1000 (offset 20000) ==='
explain (analyze, buffers) select * from products order by id offset 20000 limit 20;

\echo '=== KEYSET trang 1000 ==='
explain (analyze, buffers) select * from products where id > :cursor_p1000 order by id limit 20;

\echo '=== OFFSET trang cuối (offset 99980) ==='
explain (analyze, buffers) select * from products order by id offset 99980 limit 20;

\echo '=== KEYSET trang cuối ==='
explain (analyze, buffers) select * from products where id > :cursor_last order by id limit 20;

\echo '=== COUNT(*) mà phân trang offset chạy kèm mỗi request ==='
explain (analyze, buffers) select count(*) from products;