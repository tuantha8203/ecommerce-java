-- CHỈ DÙNG CHO DEV. Thêm 100.000 sản phẩm mẫu để đo phân trang.
-- Chạy lại được: SKU đã có thì bỏ qua.
insert into products (sku, name, description, price, category_id)
select 'SEED-' || lpad(n::text, 6, '0'),
       'Sản phẩm mẫu ' || n,
       null,
       (1 + (n * 7919) % 2000) * 1000,   -- giá từ 1.000 đến 2.000.000, rải đều và lặp lại được
       1 + n % 3                         -- xoay vòng 3 danh mục của V2
from generate_series(1, 100000) as n
on conflict (sku) do nothing;

-- Cập nhật thống kê để planner ước lượng đúng với bảng vừa lớn lên
analyze products;

select count(*) as total_products from products;