package vn.seminar.hibernate.demo;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import vn.seminar.hibernate.data.DatabaseSeeder;
import vn.seminar.hibernate.entity.Student;

import java.util.UUID;

/** Bốn demo CRUD độc lập; thao tác và giá trị mẫu nằm ngay trong từng hàm. */
public final class CrudDemo {
    private final SessionFactory factory;
    private final DemoConsole console;

    public CrudDemo(SessionFactory factory) {
        this(factory, new DemoConsole(false));
    }

    public CrudDemo(SessionFactory factory, DemoConsole console) {
        this.factory = factory;
        this.console = console;
    }

    public void runCreateDemo() {
        resetSamples("CREATE");
        showDatabase("TRƯỚC THAO TÁC - TOÀN BỘ BẢNG STUDENTS");
        console.section("THAO TÁC TRONG CODE");
        console.code("Student student = new Student(\"Sinh viên Demo\", \"create@demo.test\", 20);",
                "session.persist(student);", "transaction.commit();");
        Long id;
        var sql = console.captureSql();
        // Chỉ thu SQL của CREATE; reset và đọc kiểm chứng nằm ngoài khối này.
        try (sql; Session session = factory.openSession()) {
            Transaction transaction = session.beginTransaction();
            try {
                Student student = new Student("Sinh viên Demo", "create@demo.test", 20);
                session.persist(student);
                // DEMO POINT: IDENTITY có thể INSERT ngay để lấy id; vẫn cần commit.
                transaction.commit();
                id = student.getId();
            } catch (RuntimeException | Error failure) {
                rollbackOnFailure(transaction, failure);
                throw failure;
            }
        }
        Student saved = readFromNewSession(id);
        DemoConsole.require(saved != null && saved.getAge() == 20, "CREATE chưa được lưu đúng.");
        console.sql(sql);
        console.info("Sinh viên vừa thêm: " + saved.getName() + " | ID: " + id);
        showDatabase("SAU COMMIT - TOÀN BỘ BẢNG STUDENTS");
        console.points("persist() đưa entity mới vào trạng thái managed.",
                "Database sinh ID; commit xác nhận dữ liệu được lưu.");
        console.success();
    }

    public Student runReadDemo() {
        resetSamples("READ");
        Long id = sampleId("an@demo.test");
        console.info("Sinh viên được chọn: An | ID: " + id);
        console.section("THAO TÁC TRONG CODE");
        console.code("Student student = session.find(Student.class, id);");
        Student student;
        var sql = console.captureSql();
        try (sql; Session session = factory.openSession()) {
            Transaction transaction = session.beginTransaction();
            try {
                // DEMO POINT: đọc theo id thực tế; không giả định id luôn là 1.
                student = session.find(Student.class, id);
                transaction.commit();
            } catch (RuntimeException | Error failure) {
                rollbackOnFailure(transaction, failure);
                throw failure;
            }
        }
        DemoConsole.require(student != null, "READ không tìm thấy sinh viên mẫu.");
        console.sql(sql);
        console.info("Đã tìm thấy: " + student.getName() + " | ID: " + student.getId());
        showDatabase("SAU READ - TOÀN BỘ BẢNG STUDENTS (KHÔNG THAY ĐỔI)");
        console.points("find() đọc entity theo khóa chính; không tìm thấy sẽ trả về null.");
        console.success();
        return student;
    }

    public void runUpdateDemo() {
        resetSamples("UPDATE + DIRTY CHECKING");
        Long id = sampleId("an@demo.test");
        console.info("Sinh viên được cập nhật: An | ID: " + id);
        showDatabase("TRƯỚC THAO TÁC - TOÀN BỘ BẢNG STUDENTS");
        console.section("THAO TÁC TRONG CODE");
        console.code("Student student = session.find(Student.class, id);", "student.setAge(21);", "transaction.commit();");
        var sql = console.captureSql();
        try (sql; Session session = factory.openSession()) {
            Transaction transaction = session.beginTransaction();
            try {
                // 1. Entity nạp trong Session hiện tại đang ở trạng thái managed.
                Student student = session.find(Student.class, id);
                // 2. Giá trị mới nằm ngay tại setter; không truyền từ hàm khác.
                student.setAge(21);
                // 3. Dirty checking flush UPDATE khi commit; không gọi update()/merge().
                transaction.commit();
            } catch (RuntimeException | Error failure) {
                rollbackOnFailure(transaction, failure);
                throw failure;
            }
        }
        Student saved = readFromNewSession(id);
        DemoConsole.require(saved != null && saved.getAge() == 21, "UPDATE chưa lưu tuổi 21.");
        console.sql(sql);
        showDatabase("SAU COMMIT - TOÀN BỘ BẢNG STUDENTS");
        console.points("Chỉ gọi setter trên entity managed.",
                "Hibernate tự sinh UPDATE nhờ dirty checking.");
        console.success();
    }

    public void runDeleteDemo() {
        resetSamples("DELETE");
        Long id = sampleId("dung@demo.test");
        console.info("Sinh viên sẽ xóa: Dũng | ID: " + id);
        showDatabase("TRƯỚC THAO TÁC - TOÀN BỘ BẢNG STUDENTS");
        console.section("THAO TÁC TRONG CODE");
        console.code("Student student = session.find(Student.class, id);",
                "session.remove(student);", "transaction.commit();");
        var sql = console.captureSql();
        try (sql; Session session = factory.openSession()) {
            Transaction transaction = session.beginTransaction();
            try {
                Student student = session.find(Student.class, id);
                session.remove(student); // DEMO POINT: đánh dấu entity managed để xóa.
                transaction.commit();
            } catch (RuntimeException | Error failure) {
                rollbackOnFailure(transaction, failure);
                throw failure;
            }
        }
        DemoConsole.require(readFromNewSession(id) == null, "DELETE chưa được lưu sau commit.");
        console.sql(sql);
        console.section("SAU COMMIT");
        console.info("Session mới: find(Student.class, " + id + ") = null");
        showDatabase("SINH VIÊN CÒN LẠI - TOÀN BỘ BẢNG STUDENTS");
        console.points("remove() đánh dấu xóa; commit lưu DELETE xuống database.");
        console.success();
    }

    /** Chạy cả CRUD trên bản ghi tạm; giữ nguyên các dòng đã có. */
    public void run() {
        console.preparation("Dùng bản ghi tạm; giữ nguyên các sinh viên đang có.");
        console.title("CRUD: CREATE");
        showDatabase("TRƯỚC THAO TÁC - TOÀN BỘ BẢNG STUDENTS");
        console.section("THAO TÁC TRONG CODE");
        console.code("new Student(\"Sinh viên Demo\", emailTạm, 20);", "session.persist(student);");
        Long id;
        var createSql = console.captureSql();
        try (createSql) {
            id = factory.fromTransaction(session -> {
                Student student = new Student(
                        "Sinh viên Demo", "demo.crud." + UUID.randomUUID() + "@demo.test", 20);
                session.persist(student);
                return student.getId();
            });
        }
        console.sql(createSql);
        DemoConsole.require(readFromNewSession(id) != null, "CREATE chưa được lưu đúng.");
        console.info("Sinh viên vừa thêm: Sinh viên Demo | ID: " + id);
        showDatabase("SAU COMMIT - TOÀN BỘ BẢNG STUDENTS");
        console.success();

        console.title("CRUD: READ");
        console.section("THAO TÁC TRONG CODE");
        console.code("session.find(Student.class, " + id + ");");
        Student before;
        var readSql = console.captureSql();
        try (readSql) {
            before = readFromNewSession(id);
        }
        DemoConsole.require(before != null, "READ không tìm thấy bản ghi vừa tạo.");
        console.sql(readSql);
        console.info("Đã tìm thấy: " + before.getName() + " | ID: " + id);
        showDatabase("SAU READ - TOÀN BỘ BẢNG STUDENTS (KHÔNG THAY ĐỔI)");
        console.success();

        console.title("CRUD: UPDATE + DIRTY CHECKING");
        console.info("Sinh viên được cập nhật: " + before.getName() + " | ID: " + id);
        showDatabase("TRƯỚC THAO TÁC - TOÀN BỘ BẢNG STUDENTS");
        console.section("THAO TÁC TRONG CODE");
        console.code("student.setAge(21);", "transaction.commit();");
        var updateSql = console.captureSql();
        try (updateSql) {
            factory.inTransaction(session -> {
                Student student = session.find(Student.class, id);
                student.setAge(21); // Giá trị thao tác vẫn hiện trực tiếp trong code.
            });
        }
        Student saved = readFromNewSession(id);
        DemoConsole.require(saved != null && saved.getAge() == 21, "UPDATE chưa lưu tuổi 21.");
        console.sql(updateSql);
        showDatabase("SAU COMMIT - TOÀN BỘ BẢNG STUDENTS");
        console.points("Hibernate tự sinh UPDATE nhờ dirty checking.");
        console.success();

        console.title("CRUD: DELETE");
        console.info("Sinh viên sẽ xóa: " + saved.getName() + " | ID: " + id);
        showDatabase("TRƯỚC THAO TÁC - TOÀN BỘ BẢNG STUDENTS");
        console.section("THAO TÁC TRONG CODE");
        console.code("session.remove(student);", "transaction.commit();");
        var deleteSql = console.captureSql();
        try (deleteSql) {
            factory.inTransaction(session -> {
                Student student = session.find(Student.class, id);
                session.remove(student);
            });
        }
        DemoConsole.require(readFromNewSession(id) == null, "DELETE chưa được lưu sau commit.");
        console.sql(deleteSql);
        console.section("SAU COMMIT");
        console.info("Session mới: find(Student.class, " + id + ") = null",
                "Đã xóa bản ghi tạm; các sinh viên có sẵn được giữ nguyên.");
        showDatabase("SINH VIÊN CÒN LẠI - TOÀN BỘ BẢNG STUDENTS");
        console.success();
    }

    private void showDatabase(String title) {
        // Luôn đọc mới toàn bộ bảng sau commit; không dùng lại object đang ở trong Session.
        // Các SELECT chỉ phục vụ hiển thị nằm ngoài khối SQL của thao tác chính.
        console.section(title);
        console.records(new DatabaseSeeder(factory).findAll());
    }

    private void resetSamples(String title) {
        new DatabaseSeeder(factory).reset();
        console.preparation("Đã reset về 4 sinh viên mẫu (xóa dữ liệu cũ).");
        console.title("CRUD: " + title);
    }

    private Long sampleId(String email) {
        return new DatabaseSeeder(factory).findAll().stream()
                .filter(student -> student.getEmail().equals(email))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Thiếu dữ liệu mẫu: " + email))
                .getId();
    }

    private Student readFromNewSession(Long id) {
        return factory.fromTransaction(session -> session.find(Student.class, id));
    }

    private static void rollbackOnFailure(Transaction transaction, Throwable failure) {
        // Chỉ xử lý lỗi thật, không phải nội dung demo rollback.
        try {
            if (transaction.isActive()) {
                transaction.rollback();
            }
        } catch (RuntimeException rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
        }
    }
}
