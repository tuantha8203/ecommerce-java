# Architecture Decision Records

ADR ghi lại một quyết định kiến trúc quan trọng: bối cảnh lúc đó, các phương án, lựa chọn và hệ quả.
Mục đích là để sau này (hoặc người mới) hiểu **vì sao** hệ thống như hiện tại.

## Khi nào viết ADR

- Quyết định khó đảo ngược hoặc tốn kém nếu sai: kiến trúc, database, cách các service giao tiếp, framework chính.
- Có nhiều phương án hợp lý và cần giải thích vì sao chọn phương án này.
- **Không** cần ADR cho chi tiết nhỏ dễ đổi (tên biến, thư viện tiện ích).

## Quy ước

- Tên file: `NNNN-tieu-de-ngan.md`. Số tăng dần, không dùng lại số cũ.
- Copy từ `0000-template.md` khi viết ADR mới.
- ADR đã `Accepted` thì **không sửa nội dung quyết định**. Muốn đổi ý: viết ADR mới, rồi đổi trạng thái ADR cũ thành
  `Superseded by ADR-xxx`. Sửa lỗi chính tả thì được.
- Mỗi ADR đi cùng PR của plan liên quan.

## Danh sách

| ADR                                            | Tiêu đề                                               | Trạng thái | Ngày       |
|------------------------------------------------|-------------------------------------------------------|------------|------------|
| [ADR-001](0001-start-with-modular-monolith.md) | Bắt đầu bằng modular monolith, tách microservices sau | Accepted   | 2026-12-07 |