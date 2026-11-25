package vn.seminar.hibernate;

import org.hibernate.SessionFactory;
import vn.seminar.hibernate.config.HibernateUtil;
import vn.seminar.hibernate.data.DatabaseSeeder;
import vn.seminar.hibernate.demo.CriteriaDemo;
import vn.seminar.hibernate.demo.CrudDemo;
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
    private Main() {
    }

    public static void main(String[] args) {
        System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
        String command = args.length == 0 ? "init" : args[0].toLowerCase(Locale.ROOT);
        // Bổ sung lệnh gọi các lớp demo riêng.
        if (args.length > 1 || !Set.of("init", "list", "reset", "help",
                "crud", "hql", "criteria", "entity-manager",
                "crud-create", "crud-read", "crud-update", "crud-delete", "crud-rollback",
                "hql-all", "hql-name", "hql-condition", "hql-sort",
                "criteria-all", "criteria-age", "criteria-dynamic").contains(command)) {
            throw new IllegalArgumentException(
                    "Lệnh hợp lệ: init, list, reset, help, crud, hql, criteria, entity-manager, "
                            + "crud-create, crud-read, crud-update, crud-delete, crud-rollback, "
                            + "hql-all, hql-name, hql-condition, hql-sort, "
                            + "criteria-all, criteria-age, criteria-dynamic.");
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
                // ===== DEMO CRUD =====
                case "crud-create" -> new CrudDemo(factory).runCreateDemo();
                case "crud-read" -> new CrudDemo(factory).runReadDemo();
                case "crud-update" -> new CrudDemo(factory).runUpdateDemo();
                case "crud-delete" -> new CrudDemo(factory).runDeleteDemo();
                case "crud-rollback" -> new CrudDemo(factory).runTransactionRollbackDemo();
                // HQL chỉ đọc;
                case "hql-all" -> {
                    seeder.reset();
                    new HqlDemo(factory).showAllStudents();
                }
                case "hql-name" -> {
                    seeder.reset();
                    new HqlDemo(factory).findStudentByName();
                }
                case "hql-condition" -> {
                    seeder.reset();
                    new HqlDemo(factory).findStudentsByCondition();
                }
                case "hql-sort" -> {
                    seeder.reset();
                    new HqlDemo(factory).sortStudents();
                }
                // ===== DEMO CRITERIA API =====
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
                // Giữ lệnh tổng hợp cũ: seed khi rỗng, không tự reset dữ liệu đã có.
                case "crud" -> {
                    seeder.seedIfEmpty();
                    new CrudDemo(factory).run();
                }
                case "hql" -> {
                    seeder.seedIfEmpty();
                    new HqlDemo(factory).run();
                }
                case "criteria" -> {
                    seeder.seedIfEmpty();
                    new CriteriaDemo(factory).run();
                }
                case "entity-manager" -> {
                    seeder.seedIfEmpty();
                    new EntityManagerDemo(factory).run();
                }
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
        // Hướng dẫn các lệnh demo bổ sung.
        System.out.println("crud  : Demo Create, Read, Dirty Checking, Rollback, Delete trên bản ghi tạm.");
        System.out.println("hql   : Demo select all, named parameter, điều kiện và order by.");
        System.out.println("criteria : Demo Criteria API lọc động (CriteriaBuilder, CriteriaQuery, Root, Predicate).");
        System.out.println("entity-manager : So sánh cùng thao tác READ bằng Session và EntityManager.");
        System.out.println("crud-create / crud-read / crud-update / crud-delete / crud-rollback:");
        System.out.println("      Mỗi lệnh RESET toàn bộ bảng về 4 mẫu, rồi chạy riêng một demo CRUD.");
        System.out.println("hql-all / hql-name / hql-condition / hql-sort:");
        System.out.println("      Mỗi lệnh RESET toàn bộ bảng về 4 mẫu, rồi chạy riêng một ví dụ HQL.");
        System.out.println("criteria-all / criteria-age / criteria-dynamic:");
        System.out.println("      Mỗi lệnh RESET toàn bộ bảng về 4 mẫu, rồi chạy riêng một ví dụ Criteria API.");
    }
}
