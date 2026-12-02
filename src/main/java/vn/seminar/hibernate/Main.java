package vn.seminar.hibernate;

import org.hibernate.SessionFactory;
import vn.seminar.hibernate.config.HibernateUtil;
import vn.seminar.hibernate.data.DatabaseSeeder;
import vn.seminar.hibernate.demo.CriteriaDemo;
import vn.seminar.hibernate.demo.CrudDemo;
import vn.seminar.hibernate.demo.DemoConsole;
import vn.seminar.hibernate.demo.EntityManagerDemo;
import vn.seminar.hibernate.demo.HqlDemo;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;

public final class Main {
    private static final Set<String> DEMO_COMMANDS = Set.of(
            "crud", "crud-create", "crud-read", "crud-update", "crud-delete",
            "hql", "hql-all", "hql-name", "hql-condition", "hql-sort", "entity-manager",
            "criteria", "criteria-all", "criteria-age", "criteria-dynamic", "criteria-injection");
    private static final Set<String> COMMANDS = Set.of(
            "init", "list", "reset", "help", "crud", "hql", "criteria", "entity-manager",
            "crud-create", "crud-read", "crud-update", "crud-delete",
            "hql-all", "hql-name", "hql-condition", "hql-sort",
            "criteria-all", "criteria-age", "criteria-dynamic", "criteria-injection");

    private Main() {
    }

    public static void main(String[] args) {
        System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
        System.setErr(new PrintStream(System.err, true, StandardCharsets.UTF_8));
        try {
            run(args);
        } catch (RuntimeException | Error failure) {
            DemoConsole.failure(System.err, failure.getMessage());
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
                    "Dùng một lệnh trong help; --sql dùng với CRUD, HQL, Criteria và entity-manager.");
        }
        if (command.equals("help")) {
            printHelp();
            return;
        }

        DemoConsole console = new DemoConsole(showSql);
        // Mọi lệnh đều in gọn: tắt log khởi động và show_sql của XML.
        // SQL thật chỉ hiện khi thêm --sql, và chỉ của thao tác đang trình bày.
        DemoConsole.quietHibernateLogs();
        boolean adminCommand = !DEMO_COMMANDS.contains(command);
        if (adminCommand) {
            Path databasePath = Path.of("data", "seminar.mv.db").toAbsolutePath().normalize();
            console.info("Database H2: " + databasePath);
        }

        try (SessionFactory factory = HibernateUtil.buildSessionFactory(configuration -> {
                    configuration.setProperty("hibernate.show_sql", "false");
                    configuration.setStatementInspector(console);
                })) {
            DatabaseSeeder seeder = new DatabaseSeeder(factory);
            switch (command) {
                case "init" -> console.info(seeder.seedIfEmpty()
                        ? "Đã tạo 4 sinh viên mẫu."
                        : "Bảng đã có dữ liệu, giữ nguyên dữ liệu hiện tại.");
                case "reset" -> {
                    seeder.reset();
                    console.info("Đã reset bảng students về 4 sinh viên mẫu.");
                }
                case "list" -> console.info("Danh sách sinh viên hiện tại:");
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
                // ===== DEMO CRITERIA API (Thành) =====
                case "criteria-all", "criteria-age", "criteria-dynamic", "criteria-injection" -> {
                    seeder.reset();
                    console.preparation("Đã reset về 4 sinh viên mẫu (xóa dữ liệu cũ).");
                    CriteriaDemo demo = new CriteriaDemo(factory, console);
                    switch (command) {
                        case "criteria-all" -> demo.showAllWithCriteria();
                        case "criteria-age" -> demo.filterByAgeDemo();
                        case "criteria-dynamic" -> demo.filterDynamicCombinedDemo();
                        case "criteria-injection" -> demo.injectionDemo();
                        default -> throw new IllegalStateException("Unexpected command: " + command);
                    }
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
                    boolean seeded = seeder.seedIfEmpty();
                    console.preparation(seeded ? "Đã khởi tạo 4 sinh viên mẫu." : "Sử dụng dữ liệu hiện có.");
                    new CriteriaDemo(factory, console).run();
                }
                case "entity-manager" -> {
                    boolean seeded = seeder.seedIfEmpty();
                    console.preparation(seeded ? "Đã khởi tạo 4 sinh viên mẫu." : "Sử dụng dữ liệu hiện có.");
                    new EntityManagerDemo(factory, console).run();
                }
                default -> throw new IllegalStateException("Unexpected command: " + command);
            }
            // Demo tự in kết quả đúng phạm vi; lệnh quản trị in toàn bộ bảng.
            if (adminCommand) {
                console.records(seeder.findAll());
            }
        }
    }

    private static void printHelp() {
        System.out.println("""
                QUẢN LÝ DỮ LIỆU
                  init   Tạo dữ liệu mẫu nếu bảng students đang rỗng (mặc định).
                  list   Xem dữ liệu, không tự thêm lại các dòng đã xóa.
                  reset  Xóa toàn bộ sinh viên và tạo lại đúng 4 sinh viên mẫu.

                CHẠY CẢ NHÓM (không tự reset dữ liệu)
                  crud            Create, Read, Dirty Checking, Delete trên bản ghi tạm.
                  hql             Select all, named parameter, điều kiện và order by.
                  criteria        Criteria API lọc động + thử SQL Injection.
                  entity-manager  Cùng thao tác READ bằng Session và EntityManager.

                CHẠY TỪNG VÍ DỤ (mỗi lệnh RESET bảng về 4 mẫu trước khi chạy)
                  crud-create   crud-read   crud-update   crud-delete
                  hql-all       hql-name    hql-condition hql-sort
                  criteria-all  criteria-age  criteria-dynamic  criteria-injection

                VÍ DỤ
                  .\\demo.cmd criteria-dynamic
                  .\\demo.cmd criteria-dynamic --sql   (thêm SQL thật Hibernate sinh ra)

                Tắt màu nếu terminal hiện ký tự lạ:  set NO_COLOR=1  (PowerShell: $env:NO_COLOR=1)
                Chạy từ thư mục chứa pom.xml.""");
    }
}
