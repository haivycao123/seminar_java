package vn.seminar.hibernate;

import org.hibernate.SessionFactory;
import vn.seminar.hibernate.config.HibernateUtil;
import vn.seminar.hibernate.data.DatabaseSeeder;
import vn.seminar.hibernate.entity.Student;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
        String command = args.length == 0 ? "init" : args[0].toLowerCase(Locale.ROOT);
        if (args.length > 1 || !Set.of("init", "list", "reset", "help").contains(command)) {
            throw new IllegalArgumentException("Lệnh hợp lệ: init, list, reset, help.");
        }
        if (command.equals("help")) {
            printHelp();
            return;
        }

        Path databasePath = Path.of("data", "seminar.mv.db").toAbsolutePath().normalize();
        System.out.println("Database H2: " + databasePath);
        try (SessionFactory factory = HibernateUtil.buildSessionFactory()) {
            DatabaseSeeder seeder = new DatabaseSeeder(factory);
            switch (command) {
                case "init" -> System.out.println(seeder.seedIfEmpty()
                        ? "Đã tạo 4 sinh viên mẫu."
                        : "Bảng đã có dữ liệu, giữ nguyên dữ liệu hiện tại.");
                case "reset" -> {
                    seeder.reset();
                    System.out.println("Đã reset bảng students về 4 sinh viên mẫu.");
                }
                case "list" -> System.out.println("Danh sách sinh viên hiện tại:");
                default -> throw new IllegalStateException("Unexpected command: " + command);
            }
            printStudents(seeder.findAll());
        }
    }

    private static void printStudents(List<Student> students) {
        System.out.printf("%n%-6s | %-12s | %-26s | %s%n", "ID", "Tên", "Email", "Tuổi");
        System.out.println("-------+--------------+----------------------------+-----");
        for (Student student : students) {
            System.out.printf("%-6d | %-12s | %-26s | %d%n",
                    student.getId(), student.getName(), student.getEmail(), student.getAge());
        }
        System.out.println("Tổng số sinh viên: " + students.size());
    }

    private static void printHelp() {
        System.out.println("init  : Tạo dữ liệu mẫu nếu bảng students đang rỗng (mặc định).");
        System.out.println("list  : Xem dữ liệu, không tự thêm lại các dòng đã xóa.");
        System.out.println("reset : Xóa toàn bộ sinh viên và tạo lại đúng 4 sinh viên mẫu.");
        System.out.println("help  : Xem hướng dẫn. Chạy từ thư mục chứa pom.xml.");
    }
}
