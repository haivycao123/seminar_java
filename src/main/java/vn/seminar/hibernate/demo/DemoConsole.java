package vn.seminar.hibernate.demo;

import jakarta.persistence.Query;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import vn.seminar.hibernate.entity.Student;

import java.io.PrintStream;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Chỉ định dạng kết quả và thu SQL; không chứa nghiệp vụ CRUD hay truy vấn HQL.
 *
 * <p>Màu ANSI chỉ bật khi chạy trực tiếp trong terminal (demo.cmd, mvnw).
 * Tắt màu: đặt biến môi trường NO_COLOR=1. Ép bật màu (IntelliJ): FORCE_COLOR=1.
 */
public final class DemoConsole implements StatementInspector {
    private static final int RULE_WIDTH = 64;
    private static final String RESET = "\u001B[0m";
    private static final String BOLD = "\u001B[1m";
    private static final String DIM = "\u001B[2m";
    private static final String RED = "\u001B[91m";
    private static final String GREEN = "\u001B[92m";
    private static final String YELLOW = "\u001B[93m";
    private static final String MAGENTA = "\u001B[95m";
    private static final String CYAN = "\u001B[96m";

    private final boolean showSql;
    private final PrintStream out;
    private final boolean color;
    private final ThreadLocal<SqlCapture> activeSql = new ThreadLocal<>();
    private String preparation = "Sử dụng dữ liệu hiện có.";

    public DemoConsole(boolean showSql) {
        this(showSql, System.out, colorSupported());
    }

    /** Dùng trong test: luôn là văn bản thuần, không có mã màu. */
    public DemoConsole(boolean showSql, PrintStream out) {
        this(showSql, out, false);
    }

    public DemoConsole(boolean showSql, PrintStream out, boolean color) {
        this.showSql = showSql;
        this.out = out;
        this.color = color;
    }

    public static boolean colorSupported() {
        if (System.getenv("NO_COLOR") != null) {
            return false;
        }
        return System.getenv("FORCE_COLOR") != null || System.console() != null;
    }

    public void preparation(String message) {
        preparation = message;
    }

    // ===== Khung tiêu đề và mục =====

    public void title(String title) {
        out.println();
        out.println(paint(CYAN, "═".repeat(RULE_WIDTH)));
        out.println(paint(BOLD + CYAN, "  " + title));
        out.println(paint(CYAN, "═".repeat(RULE_WIDTH)));
        out.println(paint(DIM, "  Chuẩn bị: " + preparation));
    }

    public void section(String title) {
        out.println();
        out.println(paint(BOLD + YELLOW, "► " + title));
    }

    /** Dòng code Java/HQL đúng như trong chương trình; chuỗi nhiều dòng được tách ra. */
    public void code(String... lines) {
        for (String block : lines) {
            for (String line : block.split("\\R")) {
                out.println(paint(DIM, "  │ ") + paint(GREEN, line));
            }
        }
    }

    /** Thông báo cho người xem (không phải code). */
    public void info(String... lines) {
        for (String line : lines) {
            out.println("  " + paint(BOLD, "→ " + line));
        }
    }

    /** Một cặp tên = giá trị (tham số, bộ lọc...). */
    public void value(String name, Object value) {
        out.println("  " + paint(MAGENTA, name + " = " + value));
    }

    /** Một bước dựng truy vấn: được áp dụng (+) hoặc bị bỏ qua (-). */
    public void step(boolean applied, String text) {
        if (applied) {
            out.println("  " + paint(GREEN, "+ " + text));
        } else {
            out.println("  " + paint(DIM, "- " + text));
        }
    }

    public void points(String... lines) {
        section("ĐIỂM DEMO");
        for (String line : lines) {
            out.println("  • " + line);
        }
    }

    public void success() {
        out.println();
        out.println(paint(BOLD + GREEN, "══ KẾT QUẢ: THÀNH CÔNG ══"));
    }

    public static void failure(PrintStream err, String message) {
        boolean color = colorSupported();
        err.println();
        err.println(color ? BOLD + RED + "══ KẾT QUẢ: THẤT BẠI ══" + RESET : "══ KẾT QUẢ: THẤT BẠI ══");
        err.println(color ? RED + "Lỗi: " + message + RESET : "Lỗi: " + message);
    }

    // ===== Bảng sinh viên =====

    public void student(Student student) {
        records(student == null ? List.of() : List.of(student));
    }

    public void students(List<Student> students) {
        table(students);
        out.println("  " + paint(BOLD, "Tìm thấy: " + students.size() + " sinh viên."));
    }

    /** Bảng CRUD/API: số dòng hiển thị được phân biệt với tổng số sinh viên trong DB. */
    public void records(List<Student> students) {
        table(students);
        out.println(paint(DIM, "  Số bản ghi hiển thị: " + students.size() + "."));
    }

    private void table(List<Student> students) {
        List<String[]> rows = new ArrayList<>();
        for (Student student : students) {
            rows.add(new String[]{String.valueOf(student.getId()), text(student.getName()),
                    text(student.getEmail()), String.valueOf(student.getAge())});
        }
        String[] header = {"ID", "Tên", "Email", "Tuổi"};
        int[] width = new int[header.length];
        for (int column = 0; column < header.length; column++) {
            width[column] = header[column].length();
            for (String[] row : rows) {
                width[column] = Math.max(width[column], row[column].length());
            }
        }
        out.println("  " + paint(DIM, border('┌', '┬', '┐', width)));
        out.println("  " + row(header, width, true));
        if (rows.isEmpty()) {
            // Không có dòng nào: gộp thành một ô để người xem thấy rõ kết quả rỗng.
            int inner = border('├', '┴', '┤', width).length() - 2;
            out.println("  " + paint(DIM, border('├', '┴', '┤', width)));
            out.println("  " + paint(DIM, "│") + padRight(" (không có dòng nào)", inner) + paint(DIM, "│"));
            out.println("  " + paint(DIM, "└" + "─".repeat(inner) + "┘"));
            return;
        }
        out.println("  " + paint(DIM, border('├', '┼', '┤', width)));
        for (String[] row : rows) {
            out.println("  " + row(row, width, false));
        }
        out.println("  " + paint(DIM, border('└', '┴', '┘', width)));
    }

    private String row(String[] cells, int[] width, boolean header) {
        String bar = paint(DIM, "│");
        StringBuilder line = new StringBuilder(bar);
        for (int column = 0; column < cells.length; column++) {
            // ID và Tuổi canh phải như số trong bảng database.
            boolean number = !header && (column == 0 || column == 3);
            String cell = number ? padLeft(cells[column], width[column]) : padRight(cells[column], width[column]);
            line.append(' ').append(header ? paint(BOLD + CYAN, cell) : cell).append(' ').append(bar);
        }
        return line.toString();
    }

    private static String border(char left, char middle, char right, int[] width) {
        StringBuilder line = new StringBuilder().append(left);
        for (int column = 0; column < width.length; column++) {
            line.append("─".repeat(width[column] + 2)).append(column == width.length - 1 ? right : middle);
        }
        return line.toString();
    }

    /** Chuẩn hóa NFC để chữ có dấu (Bình, Dũng) chiếm đúng một ô, bảng không lệch. */
    private static String text(String value) {
        return value == null ? "null" : Normalizer.normalize(value, Normalizer.Form.NFC);
    }

    private static String padRight(String value, int width) {
        return value + " ".repeat(width - value.length());
    }

    private static String padLeft(String value, int width) {
        return " ".repeat(width - value.length()) + value;
    }

    // ===== Tham số và SQL =====

    public void parameters(Query query, String... names) {
        section("THAM SỐ");
        for (String name : names) {
            // In chính giá trị đã bind, tránh phần mô tả khác với truy vấn thực thi.
            value(name, query.getParameterValue(name));
        }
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
        section("SQL THỰC TẾ HIBERNATE GỬI XUỐNG DB (dấu ? là tham số)");
        if (capture.statements.isEmpty()) {
            out.println(paint(DIM, "  Không phát sinh SQL trong thao tác này."));
        }
        for (int i = 0; i < capture.statements.size(); i++) {
            List<String> lines = formatSql(capture.statements.get(i));
            String number = (i + 1) + ". ";
            for (int line = 0; line < lines.size(); line++) {
                String prefix = line == 0 ? number : " ".repeat(number.length());
                out.println("  " + prefix + paint(MAGENTA, lines.get(line)));
            }
        }
    }

    /** Ngắt SQL dài thành nhiều dòng tại các từ khóa chính cho dễ đọc trên máy chiếu. */
    static List<String> formatSql(String sql) {
        String oneLine = sql.replaceAll("\\s+", " ").strip();
        String broken = oneLine.replaceAll(
                "(?i) (from|where|and|order by|set|values) ", "\n$1 ");
        List<String> lines = new ArrayList<>();
        for (String line : broken.split("\n")) {
            String keyword = line.split(" ", 2)[0].toLowerCase();
            // Thụt "and" sâu hơn "where" để thấy từng điều kiện Predicate.
            lines.add(lines.isEmpty() ? line : (keyword.equals("and") ? "    " : "  ") + line);
        }
        return lines;
    }

    private String paint(String style, String text) {
        return color ? style + text + RESET : text;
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

    /** Dùng trước khi khởi tạo factory để màn hình demo không lẫn log khởi động. */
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
