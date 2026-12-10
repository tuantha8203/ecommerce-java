# Backlog

Kiến thức gặp ngoài plan, để làm sau (quy tắc giữ plan nhỏ trong spec).

- [ ] **`FOR UPDATE SKIP LOCKED`** (gặp ở P33): nhiều instance cùng chạy job, mỗi instance khoá và xử lý một lô dòng khác nhau
  (khác ShedLock: khoá cả job, instance thua bỏ qua lượt). Dự định dùng cho outbox relay ở P46 để chạy 2 relay song song
  mà không gửi trùng sự kiện.
