package vn.seminar.hibernate;

import org.hibernate.SessionFactory;
import vn.seminar.hibernate.config.HibernateUtil;
import vn.seminar.hibernate.data.DatabaseSeeder;
import vn.seminar.hibernate.demo.CriteriaDemo;
import vn.seminar.hibernate.demo.CrudDemo;
import vn.seminar.hibernate.demo.DemoConsole;
import vn.seminar.hibernate.demo.EntityManagerDemo;
import vn.seminar.hibernate.demo.HqlDemo;
import vn.seminar.hibernate.entity.Student;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class Main {
    private static final Set<String> DEMO_COMMANDS = Set.of(
            "crud", "crud-create", "crud-read", "crud-update", "crud-delete",
            "hql", "hql-all", "hql-name", "hql-condition", "hql-sort", "entity-manager");
    private static final Set<String> COMMANDS = Set.of(
            "init", "list", "reset", "help", "crud", "hql", "criteria", "entity-manager",
            "crud-create", "crud-read", "crud-update", "crud-delete",
            "hql-all", "hql-name", "hql-condition", "hql-sort",
            "criteria-all", "criteria-age", "criteria-dynamic");

    private Main() {
    }

    public static void main(String[] args) {
        System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
        System.setErr(new PrintStream(System.err, true, StandardCharsets.UTF_8));
        try {
            run(args);
        } catch (RuntimeException | Error failure) {
            System.err.println("\nKẾT QUẢ: THẤT BẠI");
            System.err.println("Lỗi: " + failure.getMessage());
            throw failure; // Maven/IDE nhận mã lỗi; không báo thành công giả.
        }
    }

    private static void run(String[] args) {
        String command = args.length == 0 ? "init" : args[0].toLowerCase(Locale.ROOT);
        boolean showSql = args.length == 2 && "--sql".equals(args[1]);
        if (args.length > 2 || !COMMANDS.contains(command)
                || (args.length == 2 && !showSql)
                || (showSql && !DEMO_COMMANDS.contains(command))) {
            throw new IllegalArgumentException(
                    "Dùng một lệnh trong help; --sql chỉ dùng với CRUD, HQL và entity-manager.");
        }
        if (command.equals("help")) {
            printHelp();
            return;
        }

        boolean compactDemo = DEMO_COMMANDS.contains(command);
        DemoConsole console = new DemoConsole(showSql);
        if (compactDemo) {
            DemoConsole.quietHibernateLogs();
        } else {
            Path databasePath = Path.of("data", "seminar.mv.db").toAbsolutePath().normalize();
            System.out.println("Database H2: " + databasePath);
        }

        // Lời gọi cũ của Vy/Criteria vẫn dùng nguyên XML. Chỉ màn hình mới tùy chỉnh SQL.
        try (SessionFactory factory = compactDemo
                ? HibernateUtil.buildSessionFactory(configuration -> {
                    configuration.setProperty("hibernate.show_sql", "false");
                    configuration.setStatementInspector(console);
                })
                : HibernateUtil.buildSessionFactory()) {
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
                // ===== DEMO CRUD =====
                case "crud-create" -> new CrudDemo(factory, console).runCreateDemo();
                case "crud-read" -> new CrudDemo(factory, console).runReadDemo();
                case "crud-update" -> new CrudDemo(factory, console).runUpdateDemo();
                case "crud-delete" -> new CrudDemo(factory, console).runDeleteDemo();
                // HQL chỉ đọc; chuẩn bị mẫu bằng reset có sẵn của Vy.
                case "hql-all", "hql-name", "hql-condition", "hql-sort" -> {
                    seeder.reset();
                    console.preparation("Đã reset về 4 sinh viên mẫu (xóa dữ liệu cũ).");
                    HqlDemo demo = new HqlDemo(factory, console);
                    switch (command) {
                        case "hql-all" -> demo.showAllStudents();
                        case "hql-name" -> demo.findStudentByName();
                        case "hql-condition" -> demo.findStudentsByCondition();
                        case "hql-sort" -> demo.sortStudents();
                        default -> throw new IllegalStateException("Unexpected command: " + command);
                    }
                }
                // ===== DEMO CRITERIA API: giữ nguyên cách chạy =====
                case "criteria-all" -> {
                    seeder.reset();
                    new CriteriaDemo(factory).showAllWithCriteria();
                }
                case "criteria-age" -> {
                    seeder.reset();
                    new CriteriaDemo(factory).filterByAgeDemo();
                }
                case "criteria-dynamic" -> {
                    seeder.reset();
                    new CriteriaDemo(factory).filterDynamicCombinedDemo();
                }
                case "crud" -> {
                    seeder.seedIfEmpty();
                    new CrudDemo(factory, console).run();
                }
                case "hql" -> {
                    boolean seeded = seeder.seedIfEmpty();
                    console.preparation(seeded ? "Đã khởi tạo 4 sinh viên mẫu." : "Sử dụng dữ liệu hiện có.");
                    new HqlDemo(factory, console).run();
                }
                case "criteria" -> {
                    seeder.seedIfEmpty();
                    new CriteriaDemo(factory).run();
                }
                case "entity-manager" -> {
                    boolean seeded = seeder.seedIfEmpty();
                    console.preparation(seeded ? "Đã khởi tạo 4 sinh viên mẫu." : "Sử dụng dữ liệu hiện có.");
                    new EntityManagerDemo(factory, console).run();
                }
                default -> throw new IllegalStateException("Unexpected command: " + command);
            }
            // Demo tự in kết quả đúng phạm vi; không in thêm toàn bộ bảng sau truy vấn lọc.
            if (!compactDemo) {
                printStudents(seeder.findAll());
            }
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
        System.out.println("crud  : Demo Create, Read, Dirty Checking, Delete trên bản ghi tạm.");
        System.out.println("hql   : Demo select all, named parameter, điều kiện và order by.");
        System.out.println("criteria : Demo Criteria API lọc động (CriteriaBuilder, CriteriaQuery, Root, Predicate).");
        System.out.println("entity-manager : So sánh cùng thao tác READ bằng Session và EntityManager.");
        System.out.println("crud-create / crud-read / crud-update / crud-delete:");
        System.out.println("      Mỗi lệnh RESET toàn bộ bảng về 4 mẫu, rồi chạy riêng một demo CRUD.");
        System.out.println("hql-all / hql-name / hql-condition / hql-sort:");
        System.out.println("      Mỗi lệnh RESET toàn bộ bảng về 4 mẫu, rồi chạy riêng một ví dụ HQL.");
        System.out.println("criteria-all / criteria-age / criteria-dynamic:");
        System.out.println("      Mỗi lệnh RESET toàn bộ bảng về 4 mẫu, rồi chạy riêng một ví dụ Criteria API.");
        System.out.println("\nMàn hình gọn, UTF-8: .\\demo.cmd crud-update");
        System.out.println("Thêm SQL thực tế:    .\\demo.cmd crud-update --sql");
        System.out.println("--sql dùng với các lệnh CRUD, HQL và entity-manager.");
    }
}
