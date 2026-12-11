# Tooling – Spotless + palantir-java-format

- **Ngày:** 2026-12-11
- **Nhánh:** `chore/spotless`
- **PR:** #41 (`62e96ed`, `9eb74f7`, `a5cc6cf`)
- **Ngoài spec:** làm giữa P39 và P40, trước khi tách service ở Phase 5

## Kiến thức trong 3 câu

1. Formatter tự động biến định dạng code thành một quy tắc build: `spotless:check` chạy ở phase `verify` và làm build
   fail, nên không ai còn phải tranh luận hay review về khoảng trắng.
2. Đưa formatter vào dự án đang có code thì format **toàn bộ trong một commit riêng**, rồi cho `git blame` bỏ qua commit
   đó (`.git-blame-ignore-revs`).
3. IDE và build phải cho **cùng một kết quả** (plugin palantir cho IntelliJ, `.editorconfig`). Nếu không, IDE sẽ liên
   tục tạo ra những thứ mà build từ chối, như wildcard import.

## Đã làm gì

| File                                                               | Thay đổi                                                                                                                                                                                                                                             |
|--------------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `pom.xml`                                                          | `spotless-maven-plugin` 3.12.0, `palantir-java-format` 2.103.0, style `PALANTIR`, `forbidWildcardImports`. Cấu hình trong `pluginManagement`, kích hoạt trong `plugins` của pom gốc. Execution `spotless-check` không ghi phase, nên chạy ở `verify` |
| Code Java                                                          | Format toàn bộ bằng `spotless:apply` trong commit `style:`                                                                                                                                                                                           |
| `catalog/ProductPageQuery`, `ProductScrollQuery`, `ProductService` | Wildcard import → import cụ thể                                                                                                                                                                                                                      |
| `.editorconfig`                                                    | `ij_java_class_count_to_use_import_on_demand = 999`, `ij_java_names_count_to_use_import_on_demand = 999`                                                                                                                                             |
| `.mvn/jvm.config`                                                  | 6 dòng `--add-exports=jdk.compiler/com.sun.tools.javac.*=ALL-UNNAMED`                                                                                                                                                                                |

## Giải phẫu

### Spotless đặt ở đâu trong build

```
pom gốc (packaging pom)
├─ pluginManagement: version + <configuration><java>palantir + forbidWildcardImports</java>
└─ plugins: kích hoạt, execution "spotless-check" (goal check → phase verify)
      │ kế thừa
      ├─ common/
      └─ app/        (catalog-service tách ra ở P40 cũng tự có)

./mvnw verify:  compile → test → package → verify (spotless:check)  ← fail nếu chưa format
./mvnw spotless:apply                                              ← sửa tại chỗ
```

### Các bước định dạng trên một file

```
file .java ──▶ palantirJavaFormat: định dạng, xoá import thừa, sắp xếp import
           ──▶ forbidWildcardImports: chỉ kiểm tra (lint), KHÔNG tự sửa được
```

Lỗi định dạng thì `apply` sửa được. Lỗi lint (wildcard import) thì phải sửa tay, vì formatter không biết `*` đang thay
cho những class nào.

### IDE và build

| Nguồn                                  | Vai trò                                                 |
|----------------------------------------|---------------------------------------------------------|
| Plugin palantir-java-format (IntelliJ) | `Ctrl+Alt+L` cho cùng kết quả với `spotless:apply`      |
| `.editorconfig` (`ij_*`)               | Cấu hình IDE nằm trong repo: không gộp thành `*`        |
| `spotless:check` trong `verify`        | Chốt chặn cuối cùng: IDE có để lọt gì thì build vẫn bắt |

Trang **Settings → Code Style** của IntelliJ chỉ hiện giá trị của scheme, **không** hiện giá trị lấy từ `.editorconfig`.
Dòng cảnh báo "Settings may be overridden by EditorConfig" là dấu hiệu `.editorconfig` đang được áp dụng. Muốn kiểm
chứng thì chạy thử `Ctrl+Alt+O` trên một file thật.

### Vì sao cần `.mvn/jvm.config`

palantir dùng API nội bộ của `javac` (`com.sun.tools.javac.*`). Module `jdk.compiler` không export các package này. Khi
chưa có quyền truy cập, `ModuleHelper` của Spotless tự mở chúng bằng `sun.misc.Unsafe`, và JDK 25 cảnh báo rằng phương
thức đó sẽ bị gỡ. Khai báo `--add-exports` trong `.mvn/jvm.config` (Maven đọc file này cho mọi lần chạy) thì
`ModuleHelper` không cần làm gì nữa, và số cảnh báo giảm từ 4 dòng xuống **0**.

## Các lệnh đã dùng

```bash
./mvnw spotless:check                    # liệt kê file sai, diff từng dòng
./mvnw spotless:apply                    # sửa tại chỗ
./mvnw verify -DskipTests                # chứng minh check gắn vào verify mà không chạy test
./mvnw -fae spotless:check               # fail-at-end: xem lỗi của mọi module trong một lần

# Tìm wildcard import (zsh: glob trong nháy)
grep -rnE '^import .*\*;' --include='*.java' . | grep -v /target/

git add -u                               # chỉ stage file đã được theo dõi và bị sửa
git --no-pager diff --stat | sort -t'|' -k2 -rn | head -5
```

## Bằng chứng DoD

| Kiểm tra                       | Kết quả                                                                                                                                |
|--------------------------------|----------------------------------------------------------------------------------------------------------------------------------------|
| `spotless:check` lần đầu       | `BUILD FAILURE` ở module `common` (fail-fast, chưa tới `app`)                                                                          |
| Palantir trên JDK 25           | Chạy được, chỉ có cảnh báo `Unsafe` → hết sau khi thêm `.mvn/jvm.config`                                                               |
| `spotless:apply` lần 2         | Không đổi gì (idempotent)                                                                                                              |
| `./mvnw clean verify`          | **303 pass**, `BUILD SUCCESS`                                                                                                          |
| Bẫy khoảng trắng + import thừa | `check` fail, diff chỉ rõ dòng sai. `verify -DskipTests` fail ở `spotless-check`. `apply` đưa file về nguyên trạng, import thừa bị xoá |
| Bẫy `import java.util.*;`      | `forbidWildcardImports(import java.util.*;)`, `apply` không tự sửa                                                                     |
| 3 file `catalog/`              | Hết wildcard import sau `Ctrl+Alt+O` với ngưỡng 999                                                                                    |

## Những điều bất ngờ

1. **palantir không mở rộng wildcard import.** Nó chỉ định dạng và sắp xếp import. Không có `forbidWildcardImports` thì
   `check` vẫn qua, còn wildcard import do IntelliJ tạo ra (mặc định từ 5 class trong cùng package) cứ tích tụ dần. Đó
   chính là nguồn gốc của 3 file trong `catalog/`.
2. **Màn hình Settings của IntelliJ "nói dối".** `.editorconfig` đặt 999 nhưng Settings vẫn hiện 5 và 3. Không có chỗ
   nào sai cả: Settings hiển thị scheme, còn EditorConfig đè lên lúc chạy. Kiểm chứng bằng hành vi thật, không bằng màn
   hình cấu hình.
3. **Thứ tự commit đã đổi so với kế hoạch.** `forbidWildcardImports` được thêm sau commit `style:`, nên phải có thêm
   commit thứ ba gồm cả quy tắc lẫn phần sửa 3 file. Gộp quy tắc và phần sửa vào một commit để commit nào cũng build
   được.
4. **Squash merge làm mất hash của commit format.** `.git-blame-ignore-revs` phải ghi hash của commit squash trên
   `main`, và hash này chỉ có sau khi merge.
5. **Maven dừng ở module đầu tiên.** Lần `check` đầu chỉ báo lỗi ở `common`. Muốn thấy toàn cảnh thì dùng `-fae`.

## Khi nào KHÔNG nên dùng

- **Format toàn bộ một lần khi nhiều người đang có nhánh dài chưa merge.** Mọi nhánh sẽ xung đột. Khi đó dùng
  `ratchetFrom origin/main` (chỉ kiểm tra file đã đổi), hoặc chọn một thời điểm đóng băng rồi format.
- **Gắn `spotless:check` vào hook pre-commit.** Mỗi lần commit phải khởi động Maven mất vài giây. Đã có IDE format khi
  lưu và `verify`/CI làm chốt chặn.
- **Chọn style chỉ vì sở thích khi nhóm đã có style ổn định.** Đổi style cũng tạo ra một commit format khổng lồ và gây
  xung đột. Lợi ích nằm ở chỗ có **một** style được tự động hoá, chứ không phải ở style nào.
- **Đặt cấu hình formatter ở từng module.** Các module sẽ trôi dạt khác nhau. Một nguồn duy nhất ở pom gốc.

## Câu hỏi phỏng vấn tự trả lời

<details>
<summary>1. Vì sao nên để build thực thi định dạng code thay vì dựa vào review?</summary>

Review về khoảng trắng tốn thời gian, dễ gây tranh cãi và không nhất quán. Formatter tự động cho kết quả xác định
(deterministic): cùng một đầu vào luôn ra cùng một đầu ra. Gắn `check` vào build thì vi phạm bị phát hiện bằng máy, và
review chỉ còn tập trung vào logic. Diff cũng nhỏ hơn vì không còn những thay đổi định dạng lẫn vào.
</details>

<details>
<summary>2. Đưa formatter vào một codebase đã có: format hết một lần hay dùng ratchet?</summary>

- **Format hết một lần** (commit riêng + `.git-blame-ignore-revs`): code nhất quán ngay, nhưng gây xung đột cho các
  nhánh đang mở. Hợp với nhóm nhỏ hoặc có thời điểm đóng băng.
- **Ratchet** (`ratchetFrom origin/main`): chỉ kiểm tra file đã đổi, không gây xung đột, nhưng code cũ có thể mãi không
  được format, và mỗi PR sửa một dòng lại kéo theo việc format cả file đó.

</details>

<details>
<summary>3. Commit format khổng lồ làm hỏng <code>git blame</code>. Xử lý thế nào?</summary>

Ghi hash commit đó vào `.git-blame-ignore-revs`, rồi chạy `git config blame.ignoreRevsFile .git-blame-ignore-revs`
(GitHub tự đọc file này ở gốc repo). Nếu repo squash merge thì phải dùng hash của commit squash trên nhánh chính, không
dùng hash trên nhánh tính năng.
</details>

<details>
<summary>4. Vì sao cấm wildcard import? Nó có làm chậm chương trình không?</summary>

Không chậm: import chỉ có ý nghĩa lúc biên dịch, bytecode như nhau. Lý do cấm là: nâng phiên bản thư viện có thể thêm
một class trùng tên và làm code không biên dịch được dù bạn không sửa dòng nào; đọc code trên GitHub không biết class
đến từ package nào; `grep` tìm người dùng một class bị sót. Google Java Style, nền của palantir, cấm cả wildcard import
thường lẫn import static.
</details>

<details>
<summary>5. <code>pluginManagement</code> khác <code>plugins</code> thế nào?</summary>

`pluginManagement` chỉ **khai báo** version và cấu hình mặc định cho module con kế thừa, không chạy gì cả. `plugins` mới
**kích hoạt** plugin trong build. Khuôn thường dùng: khai báo đầy đủ trong `pluginManagement` ở pom cha, rồi kích hoạt
bằng một khối ngắn (chỉ groupId, artifactId, execution) ở nơi cần.
</details>

<details>
<summary>6. Vì sao palantir hoặc google-java-format cần <code>--add-exports</code> trên JDK mới?</summary>

Chúng dùng parser của `javac` qua các package nội bộ `com.sun.tools.javac.*`. Từ JDK 16, các package nội bộ bị đóng mặc
định (strong encapsulation). `--add-exports jdk.compiler/<package>=ALL-UNNAMED` mở chúng cho code trên classpath. Không
có cờ này thì Spotless phải tự mở bằng `sun.misc.Unsafe`, một con đường JDK đang dần loại bỏ.
</details>

<details>
<summary>7. Làm sao để IDE và build không "cãi nhau" về định dạng?</summary>

Dùng **cùng một engine**: plugin palantir cho IntelliJ thay cho formatter mặc định. Đưa những cấu hình IDE còn lại vào
repo (`.editorconfig` với `ij_*`) thay vì để mỗi người tự chỉnh. Và giữ build làm chốt chặn: IDE có để lọt gì thì
`verify` vẫn bắt.
</details>