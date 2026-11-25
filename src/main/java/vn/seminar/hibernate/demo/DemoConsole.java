package vn.seminar.hibernate.demo;

import jakarta.persistence.Query;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import vn.seminar.hibernate.entity.Student;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Chỉ định dạng kết quả và thu SQL; không chứa nghiệp vụ CRUD hay truy vấn HQL. */
public final class DemoConsole implements StatementInspector {
    private final boolean showSql;
    private final PrintStream out;
    private final ThreadLocal<SqlCapture> activeSql = new ThreadLocal<>();
    private String preparation = "Sử dụng dữ liệu hiện có.";

    public DemoConsole(boolean showSql) {
        this(showSql, System.out);
    }

    public DemoConsole(boolean showSql, PrintStream out) {
        this.showSql = showSql;
        this.out = out;
    }

    public void preparation(String message) {
        preparation = message;
    }

    public void title(String title) {
        out.println("\n========== " + title + " ==========");
        out.println("\nChuẩn bị: " + preparation);
    }

    public void section(String title) {
        out.println("\n" + title);
    }

    public void code(String... lines) {
        for (String line : lines) {
            out.println(line);
        }
    }

    public void student(Student student) {
        records(student == null ? List.of() : List.of(student));
    }

    public void students(List<Student> students) {
        table(students);
        out.println("Tìm thấy: " + students.size() + " sinh viên.");
    }

    /** Bảng CRUD/API: số dòng hiển thị được phân biệt với tổng số sinh viên trong DB. */
    public void records(List<Student> students) {
        table(students);
        out.println("Số bản ghi hiển thị: " + students.size() + ".");
    }

    private void table(List<Student> students) {
        int nameWidth = Math.max(3, students.stream().mapToInt(s -> s.getName().length()).max().orElse(3));
        int emailWidth = Math.max(5, students.stream().mapToInt(s -> s.getEmail().length()).max().orElse(5));
        int idWidth = Math.max(2, students.stream().mapToInt(s -> s.getId().toString().length()).max().orElse(2));
        String format = "%-" + idWidth + "s | %-" + nameWidth + "s | %-" + emailWidth + "s | %s%n";
        out.printf(format, "ID", "Tên", "Email", "Tuổi");
        out.println("-".repeat(idWidth) + "-+-" + "-".repeat(nameWidth)
                + "-+-" + "-".repeat(emailWidth) + "-+-----");
        for (Student student : students) {
            out.printf(format, student.getId(), student.getName(), student.getEmail(), student.getAge());
        }
    }

    public void parameters(Query query, String... names) {
        section("THAM SỐ");
        for (String name : names) {
            // In chính giá trị đã bind, tránh phần mô tả khác với truy vấn thực thi.
            out.println(name + " = " + query.getParameterValue(name));
        }
    }

    public void points(String... lines) {
        section("ĐIỂM DEMO");
        code(lines);
    }

    public void success() {
        out.println("\nKẾT QUẢ: THÀNH CÔNG");
    }

    public static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }

    public SqlCapture captureSql() {
        if (activeSql.get() != null) {
            throw new IllegalStateException("Không mở hai khối SQL lồng nhau.");
        }
        SqlCapture capture = new SqlCapture();
        activeSql.set(capture);
        return capture;
    }

    @Override
    public String inspect(String sql) {
        SqlCapture capture = activeSql.get();
        if (showSql && capture != null) {
            capture.statements.add(sql);
        }
        return sql; // Không thay đổi SQL Hibernate gửi xuống database.
    }

    public void sql(SqlCapture capture) {
        if (!showSql) {
            return;
        }
        section("SQL THỰC TẾ (dấu ? là tham số JDBC)");
        if (capture.statements.isEmpty()) {
            out.println("Không phát sinh SQL trong thao tác này.");
        }
        for (int i = 0; i < capture.statements.size(); i++) {
            out.println((i + 1) + ". " + capture.statements.get(i).replaceAll("\\s+", " ").strip());
        }
    }

    /** Chỉ thu câu lệnh trong thao tác chính; reset và đọc kiểm chứng nằm ngoài khối. */
    public final class SqlCapture implements AutoCloseable {
        private final List<String> statements = new ArrayList<>();
        private boolean closed;

        public List<String> statements() {
            return List.copyOf(statements);
        }

        @Override
        public void close() {
            if (!closed) {
                activeSql.remove();
                closed = true;
            }
        }
    }

    /** Dùng trước khi khởi tạo factory cho các lệnh demo có màn hình gọn. */
    public static void quietHibernateLogs() {
        Logger.getLogger("org.hibernate").setLevel(Level.WARNING);
        for (var handler : Logger.getLogger("").getHandlers()) {
            var previousFilter = handler.getFilter();
            handler.setFilter(record ->
                    (previousFilter == null || previousFilter.isLoggable(record))
                            // Cảnh báo pool mặc định đã biết ở DB seminar; giữ các lỗi/cảnh báo khác.
                            && !(record.getLoggerName() != null
                            && record.getLoggerName().startsWith("org.hibernate")
                            && record.getMessage() != null
                            && record.getMessage().contains("HHH10001002")));
        }
    }
}
