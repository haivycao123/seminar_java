# Thực hành Hibernate và JPA cho seminar

Project khởi đầu giúp bạn kiểm tra kết nối database, ánh xạ entity `Student` và chuẩn bị dữ liệu cho các phần CRUD, HQL và Criteria. Database được lưu trên máy để có thể chạy lại và quan sát thay đổi giữa các lần demo.

## 1. Chuẩn bị môi trường

- Cài **JDK 21**. Cần JDK đầy đủ để biên dịch project.
- Dùng PowerShell và mở terminal tại thư mục chứa `pom.xml`.
- Có Internet trong lần chạy đầu để Maven Wrapper tải Maven và các dependency. Bạn không cần cài Maven riêng.

Các phiên bản của project:

| Thành phần | Phiên bản |
|---|---|
| Java | 21 |
| Maven được Maven Wrapper tải | 3.9.16 |
| Hibernate ORM | 7.4.17.Final |
| H2 | 2.5.252 |

Chạy từ thư mục gốc project:

```powershell
Set-Location 'D:\project\Java\Seminar'
java -version
```

Trên máy hiện tại, `java` trên `PATH` đã là JDK 21 nhưng `JAVA_HOME` đang trỏ sai. Sửa biến này cho **phiên PowerShell hiện tại**, rồi kiểm tra Maven:

```powershell
$env:JAVA_HOME = Split-Path (Split-Path (Get-Command java).Source)
.\mvnw.cmd -version
```

Kết quả cần hiển thị Maven 3.9.16 và Java 21. Khi mở terminal mới, cần sửa lại `JAVA_HOME` nếu bạn chưa chỉnh biến môi trường Windows. Nếu dùng máy khác, hãy đặt `JAVA_HOME` vào thư mục JDK 21 thực tế, không phải thư mục `bin`.

## 2. Chạy lần đầu

```powershell
.\mvnw.cmd compile exec:java "-Dexec.args=init"
```

Hibernate khởi tạo schema demo nếu cần. Lệnh `init` chỉ thêm bốn sinh viên mẫu khi bảng `students` đang rỗng; nếu đã có dữ liệu, lệnh giữ nguyên dữ liệu đó. Không truyền đối số cũng chạy chế độ `init`:

```powershell
.\mvnw.cmd compile exec:java
```

Ứng dụng in vị trí database tuyệt đối và các sinh viên. Sau lần khởi tạo thành công, nội dung cần thấy như sau; ví dụ này lược bỏ cột `id`:

```text
An    | an@demo.test   | 20
Bình  | binh@demo.test | 22
Chi   | chi@demo.test  | 19
Dũng  | dung@demo.test | 24
```

`id` do database sinh tự động. Không giả định id luôn là 1, 2, 3, 4. Tên Java `name` được ánh xạ vào cột `full_name` trong bảng `students`.

## 3. Xem và khôi phục dữ liệu demo

Xem dữ liệu hiện tại:

```powershell
.\mvnw.cmd compile exec:java "-Dexec.args=list"
```

Lệnh `list` không thêm dữ liệu mẫu. Khi database mới chưa có bảng, cấu hình khởi động vẫn có thể tạo schema; danh sách lúc đó rỗng.

Khôi phục chính xác bốn sinh viên mẫu trước buổi demo:

```powershell
.\mvnw.cmd compile exec:java "-Dexec.args=reset"
```

**`reset` xóa toàn bộ sinh viên hiện có**, rồi thêm lại bốn bản ghi mẫu với id 1–4 trong cùng một transaction. Sau khi commit, bộ đếm id được đặt lại để sinh viên thêm tiếp theo nhận id 5.

Xem các lệnh được hỗ trợ:

```powershell
.\mvnw.cmd compile exec:java "-Dexec.args=help"
```

## 4. Mở project bằng IntelliJ IDEA

1. Chọn **Open**, mở `pom.xml` và tải project dưới dạng Maven.
2. Chọn **Project SDK = JDK 21**. Kiểm tra JDK của Maven trong Settings cũng là JDK 21.
3. Đợi IDE tải dependency. Mở `vn.seminar.hibernate.Main` và tạo cấu hình chạy.
4. Đặt **Working directory** là thư mục gốc project, chẳng hạn `D:\project\Java\Seminar`.
5. Trong **Program arguments**, nhập `init`, `list`, `reset` hoặc `help`, rồi chạy `Main`.

Đường dẫn H2 là đường dẫn tương đối theo working directory. Chạy từ thư mục khác có thể tạo một database khác; hãy đối chiếu vị trí tuyệt đối ứng dụng in ra.

## 5. Hiểu các file và mở rộng bài seminar

```text
src/main/java/vn/seminar/hibernate/
  Main.java
  entity/Student.java
  config/HibernateUtil.java
  data/DatabaseSeeder.java
src/main/resources/hibernate.cfg.xml
```

- `Student.java`: mapping `@Entity`, khóa `Long` sinh bằng `IDENTITY`, các thuộc tính `name`, `email`, `age`; `name` ánh xạ vào `full_name`.
- `HibernateUtil.java`: đọc cấu hình, đăng ký entity `Student` và tạo `SessionFactory`. `Main` tạo factory một lần, dùng lại và đóng khi kết thúc ứng dụng.
- `DatabaseSeeder.java`: `seedIfEmpty()` khởi tạo khi bảng rỗng, `reset()` khôi phục dữ liệu mẫu và `findAll()` đọc danh sách. Dùng các hàm này để chuẩn bị dữ liệu trước demo.
- `Main.java`: nhận lệnh và điều phối chạy. Thêm lời gọi demo tại đây khi cả nhóm đã thống nhất cách chạy.
- `hibernate.cfg.xml`: JDBC URL, tài khoản H2 và cấu hình Hibernate; entity được đăng ký trong `HibernateUtil`. `hbm2ddl.auto=update` chỉ dành cho database demo có thể bỏ đi; dự án thực tế cần quản lý thay đổi schema riêng.

Các thành viên có thể thêm lớp riêng cho CRUD, HQL, JPA hoặc Criteria trong package `vn.seminar.hibernate`. Dùng cùng entity và database; tách phần tạo dữ liệu khỏi thao tác cần minh họa. Mỗi đơn vị công việc cần mở và đóng session đúng phạm vi, commit khi thành công và rollback khi lỗi.

Để các phần dùng cùng đầu vào, chạy `reset` trước khi diễn tập. Ví dụ truy vấn tuổi từ 21 phải trả về Bình và Dũng; tuổi từ 23 chỉ còn Dũng. Sau demo sửa hoặc xóa, dữ liệu tiếp tục được lưu cho lần chạy sau; `init` không tự hoàn tác các thay đổi đó.

## 6. Xem H2 trong IDE

Project dùng URL `jdbc:h2:./data/seminar`, user `sa`, mật khẩu để trống. File dữ liệu nằm tại `data/seminar.mv.db` dưới working directory.

1. Dừng ứng dụng Java trước khi kết nối từ công cụ database của IDE để tránh khóa file.
2. Tạo kết nối **H2** và chọn driver H2 phù hợp với phiên bản project. Công cụ database của IDE có thể yêu cầu tải driver.
3. Dùng đường dẫn tuyệt đối tới đúng database. Với thư mục project hiện tại, JDBC URL là:

```text
jdbc:h2:file:D:/project/Java/Seminar/data/seminar;IFEXISTS=TRUE
```

4. Nhập user `sa`, mật khẩu trống. `IFEXISTS=TRUE` giúp phát hiện sai đường dẫn thay vì tạo nhầm database mới.
5. Mở bảng `STUDENTS` hoặc chạy `SELECT * FROM students ORDER BY id;`. Ngắt kết nối IDE trước khi chạy ứng dụng lại.

Nếu chuyển project sang nơi khác, thay đường dẫn bằng vị trí database ứng dụng in ra. Project không khởi chạy H2 Console server.

## 7. Kiểm tra trước khi trình bày

```powershell
.\mvnw.cmd verify
```

Sau khi kiểm tra thành công, chạy `reset` rồi `list` để xác nhận dữ liệu. Chạy thử các phần demo theo đúng thứ tự và chuẩn bị ảnh SQL hoặc kết quả console dự phòng. Nếu dấu tiếng Việt bị sai trong terminal, kiểm tra encoding UTF-8 của terminal và file nguồn; dữ liệu mẫu đúng cần hiển thị tên Bình và Dũng.

Nếu gặp lỗi `JAVA_HOME`, thực hiện lại bước 1. Nếu lỗi tải dependency, kiểm tra Internet hoặc cấu hình proxy Maven. Nếu H2 báo database đang được dùng, đóng kết nối database trong IDE và dừng lần chạy Java trước đó.

## 8. Chạy demo CRUD, HQL, Criteria và EntityManager

Mở PowerShell tại thư mục chứa `pom.xml` và dùng lệnh chạy demo:

```powershell
Set-Location 'D:\DAIHOC\JAVA\seminar_java'
.\demo.cmd crud-update
.\demo.cmd hql-condition
.\demo.cmd entity-manager
```

Mặc định hiển thị màn hình demo gọn, tiếng Việt UTF-8. Để xem thêm SQL thực tế
của thao tác đang trình bày, thêm `--sql`:

```powershell
.\demo.cmd crud-update --sql
.\demo.cmd hql-condition --sql
.\demo.cmd entity-manager --sql
.\demo.cmd criteria-dynamic --sql
```

SQL khởi tạo/reset và đọc kiểm chứng không chen vào khối SQL của thao tác chính.
`--sql` áp dụng cho mọi lệnh demo (CRUD, HQL, Criteria, `entity-manager`).

Màn hình demo có màu khi chạy trong terminal (Windows Terminal, PowerShell, cmd).
Nếu terminal hiện ký tự lạ kiểu `[96m`, tắt màu rồi chạy lại:

```powershell
$env:NO_COLOR = 1      # PowerShell; cmd dùng: set NO_COLOR=1
.\demo.cmd criteria-dynamic
```

Trong IntelliJ, muốn có màu thì thêm biến môi trường `FORCE_COLOR=1` vào cấu hình chạy.

Thay `crud-update` bằng một trong các đối số sau:

| Đối số | Demo |
|---|---|
| `crud` | Chạy toàn bộ CRUD và dirty checking trên bản ghi tạm. |
| `crud-create` | Chạy riêng Create. |
| `crud-read` | Chạy riêng Read. |
| `crud-update` | Chạy riêng Update và dirty checking. |
| `crud-delete` | Chạy riêng Delete. |
| `hql` | Chạy toàn bộ ví dụ HQL. |
| `hql-all` | Truy vấn tất cả sinh viên. |
| `hql-name` | Truy vấn theo tên bằng named parameter. |
| `hql-condition` | Truy vấn theo điều kiện tuổi. |
| `hql-sort` | Sắp xếp sinh viên theo tuổi. |
| `criteria` | Chạy toàn bộ ví dụ Criteria API (lọc động + SQL Injection). |
| `criteria-all` | Criteria không bộ lọc, sắp xếp theo tuổi. |
| `criteria-age` | Criteria lọc `minAge = 21`, sắp xếp giảm dần. |
| `criteria-dynamic` | Criteria kết hợp tên chứa `'n'` và tuổi `20..22`. |
| `criteria-injection` | Thử nhập `' or 1=1 --` vào ô tên: trả về 0 dòng, giá trị được bind. |
| `entity-manager` | So sánh thao tác đọc bằng Session và EntityManager. |

**Các lệnh `crud-*`, `hql-*` và `criteria-*` xóa toàn bộ sinh viên hiện có và tạo lại bốn mẫu
trước khi chạy.** Các lệnh `crud`, `hql`, `criteria`, `entity-manager` không tự reset dữ liệu;
chỉ thêm mẫu nếu bảng rỗng.

Trong IntelliJ IDEA, chạy `vn.seminar.hibernate.Main`, nhập đối số tương ứng
(ví dụ `crud-update` hoặc `crud-update --sql`) vào **Program arguments**, đặt
**Working directory** là thư mục gốc project và chọn console encoding **UTF-8**.
Có thể thêm VM options sau để đồng bộ encoding khi chạy từ IDE:

```text
-Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8
```

Nếu muốn chạy trực tiếp bằng Maven trong PowerShell:

```powershell
chcp 65001 > $null
[Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)
.\mvnw.cmd -q compile exec:java "-Dexec.args=crud-update --sql"
```

`demo.cmd` tự dùng cache `.maven-cache` nếu thư mục này có sẵn. Khi chạy Maven
trực tiếp, có thể thêm `"-Dmaven.repo.local=.maven-cache"`:

```powershell
.\mvnw.cmd -q "-Dmaven.repo.local=.maven-cache" compile exec:java "-Dexec.args=crud-update"
```

## Tài liệu chính thức

- [Hibernate ORM 7.4 Quick Start](https://docs.hibernate.org/orm/7.4/quickstart/html_single/)
- [H2 Cheat Sheet](https://h2database.com/html/cheatSheet.html)
- [Apache Maven Wrapper](https://maven.apache.org/wrapper/)
