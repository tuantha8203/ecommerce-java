# Quy ước làm việc

## Nhánh

- `main`: luôn chạy được, chỉ cập nhật qua Pull Request.
- Mỗi plan một nhánh: `plan/P<số>-<tên-ngắn>`, ví dụ `plan/P02-maven-multi-module`.
- Sửa lỗi nằm ngoài plan: `fix/<tên-ngắn>`.

## Commit – Conventional Commits

Định dạng: `<type>(<scope>): <mô tả ngắn>`. Mô tả viết thì hiện tại, chữ thường, không có dấu chấm cuối.

| type     | Dùng khi                             |
|----------|--------------------------------------|
| feat     | Thêm tính năng                       |
| fix      | Sửa lỗi                              |
| docs     | Chỉ sửa tài liệu                     |
| test     | Thêm/sửa test                        |
| refactor | Đổi cấu trúc code, không đổi hành vi |
| chore    | Cấu hình, build, việc lặt vặt        |
| ci       | Pipeline CI/CD                       |

Ví dụ: `feat(catalog): add product search endpoint`, `fix(order): prevent duplicate order on retry`.

## Pull Request

- Tiêu đề PR theo đúng định dạng commit, vì squash merge lấy tiêu đề PR làm commit trên `main`.
- Điền đủ template, tự review theo checklist trước khi merge.
- Merge bằng **Squash and merge**.