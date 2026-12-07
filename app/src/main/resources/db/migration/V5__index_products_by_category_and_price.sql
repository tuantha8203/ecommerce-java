-- Phục vụ GET /api/v1/products?categoryId=&minPrice=&maxPrice=
-- Quy tắc thứ tự cột: cột so sánh BẰNG (=) đứng trước, cột so sánh KHOẢNG (between, <, >) đứng sau.
-- Với category_id = ? đứng trước, mọi dòng của một danh mục nằm liền nhau và đã sắp theo giá:
-- khoảng giá trở thành MỘT đoạn liên tục trong index.
create index ix_products_category_id_price on products (category_id, price);

-- Index chỉ có category_id (P12) giờ thừa: index mới có cùng cột đầu nên phục vụ được mọi câu
-- lọc theo category_id, kể cả việc kiểm tra khoá ngoại khi xoá danh mục. Giữ cả hai chỉ tốn
-- thêm dung lượng và làm chậm mọi INSERT/UPDATE.
drop index ix_products_category_id;