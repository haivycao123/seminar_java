package vn.seminar.hibernate.demo;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import vn.seminar.hibernate.data.DatabaseSeeder;
import vn.seminar.hibernate.entity.Student;

import java.util.UUID;

/**
 * Mỗi thao tác là một unit of work với Session riêng.
 * run() chạy CRUD trên bản ghi tạm, giữ nguyên dữ liệu có sẵn.
 * Các hàm run...Demo() chạy độc lập trên bốn mẫu sau reset.
 */
public final class CrudDemo {
    private final SessionFactory factory;

    public CrudDemo(SessionFactory factory) {
        this.factory = factory;
    }

    // ===== DEMO ĐỘC LẬP: chọn đúng hàm cần trình bày =====
    public void runCreateDemo() {
        resetSamples("CREATE");
        Long id = create("Sinh viên Demo", "create@demo.test", 20);
        printStudent("Sau persist + commit (bảng có 5 sinh viên)", read(id));
    }

    public void runReadDemo() {
        resetSamples("READ");
        Long id = sampleId("an@demo.test");
        // DEMO POINT: lấy id thực tế, không giả định An luôn có id = 1.
        printStudent("Session.find(Student.class, id)", read(id));
    }

    public void runUpdateDemo() {
        resetSamples("UPDATE + DIRTY CHECKING");
        Long id = sampleId("an@demo.test");
        printStudent("Trước update", read(id));
        updateAge(id, 21);
        printStudent("Sau setter + commit, đọc lại bằng Session mới", read(id));
    }

    public void runDeleteDemo() {
        resetSamples("DELETE");
        Long id = sampleId("dung@demo.test");
        printStudent("Sinh viên sẽ xóa", read(id));
        delete(id);
        if (read(id) != null) {
            throw new IllegalStateException("DELETE chưa được lưu sau commit.");
        }
        System.out.println("Sau remove + commit: find(id) = null; còn An, Bình, Chi.");
    }

    public void runTransactionRollbackDemo() {
        resetSamples("TRANSACTION / ROLLBACK");
        Long id = sampleId("an@demo.test");
        int originalAge = read(id).getAge();
        rollbackAgeChange(id, 99);
        Student afterRollback = read(id);
        if (afterRollback == null || afterRollback.getAge() != originalAge) {
            throw new IllegalStateException("Rollback không giữ nguyên tuổi đã commit.");
        }
        printStudent("Sau lỗi và rollback: An vẫn 20 tuổi", afterRollback);
    }

    // Giữ demo tổng hợp ban đầu để có thể chạy cả chuỗi trên một bản ghi tạm.
    public void run() {
        System.out.println("\n=== CRUD, DIRTY CHECKING, TRANSACTION / ROLLBACK ===");
        // Dùng bản ghi tạm; không sửa/xóa An, Bình, Chi, Dũng
        Long id = create("Sinh viên Demo", "demo.crud." + UUID.randomUUID() + "@demo.test", 20);
        System.out.println("CREATE: id được DB sinh = " + id);
        printStudent("READ bằng Session mới", read(id));

        updateAge(id, 21);
        printStudent("UPDATE sau commit, đọc lại bằng Session mới", read(id));

        rollbackAgeChange(id, 99);
        Student afterRollback = read(id);
        if (afterRollback == null || afterRollback.getAge() != 21) {
            throw new IllegalStateException("Rollback không khôi phục tuổi đã commit.");
        }
        printStudent("ROLLBACK: tuổi vẫn là 21", afterRollback);

        delete(id);
        if (read(id) != null) {
            throw new IllegalStateException("Sinh viên vẫn tồn tại sau delete + commit.");
        }
        System.out.println("DELETE: Session mới find(id) trả về null.");
    }

    public Long create(String name, String email, int age) {
        // 1. Mở Session; try-with-resources tự đóng Session ở cuối hàm.
        try (Session session = factory.openSession()) {
            // 2. Bắt đầu transaction.
            Transaction transaction = session.beginTransaction();
            try {
                // 3. CREATE: transient -> managed bằng persist().
                Student student = new Student(name, email, age);
                session.persist(student);
                // DEMO POINT: IDENTITY có thể INSERT ngay để lấy id;
                // có id chưa đồng nghĩa transaction đã commit.
                transaction.commit(); // 4. Commit; 5. đóng Session khi ra khỏi try.
                return student.getId();
            } catch (RuntimeException | Error failure) {
                rollback(transaction, failure);
                throw failure;
            }
        }
    }

    public Student read(Long id) {
        try (Session session = factory.openSession()) {
            Transaction transaction = session.beginTransaction();
            try {
                // READ: find() theo khóa chính; không tìm thấy thì trả null.
                Student student = session.find(Student.class, id);
                transaction.commit();
                // DEMO POINT: sau khi Session đóng, entity trở thành detached.
                // Student hiện chỉ có thuộc tính cơ bản nên có thể in ngoài Session.
                return student;
            } catch (RuntimeException | Error failure) {
                rollback(transaction, failure);
                throw failure;
            }
        }
    }

    public void updateAge(Long id, int newAge) {
        try (Session session = factory.openSession()) {
            Transaction transaction = session.beginTransaction();
            try {
                // UPDATE: nạp entity trong Session đang mở để nó là managed.
                Student student = requireStudent(session, id);
                student.setAge(newAge);
                // DEMO POINT: KHÔNG gọi update()/merge()/persist() lần nữa.
                // Dirty checking phát hiện setter; commit flush UPDATE rồi commit DB.
                transaction.commit();
            } catch (RuntimeException | Error failure) {
                rollback(transaction, failure);
                throw failure;
            }
        }
    }

    public void delete(Long id) {
        try (Session session = factory.openSession()) {
            Transaction transaction = session.beginTransaction();
            try {
                // DELETE: nạp managed entity rồi remove(), commit để lưu DELETE.
                session.remove(requireStudent(session, id));
                transaction.commit();
            } catch (RuntimeException | Error failure) {
                rollback(transaction, failure);
                throw failure;
            }
        }
    }

    public void rollbackAgeChange(Long id, int temporaryAge) {
        try (Session session = factory.openSession()) {
            Transaction transaction = session.beginTransaction();
            try {
                Student student = requireStudent(session, id);
                student.setAge(temporaryAge);
                session.flush();
                // DEMO POINT: SQL UPDATE đã gửi xuống DB, nhưng flush != commit.
                // Mô phỏng lỗi nghiệp vụ SAU flush để thấy DB hoàn tác được UPDATE.
                throw new DemoRollbackException();
            } catch (DemoRollbackException expected) {
                transaction.rollback();
                System.out.println("Lỗi mô phỏng sau flush -> rollback transaction.");
                // Không dùng lại entity vừa rollback: giá trị Java có thể vẫn là 99.
                // Hàm gọi sẽ đọc bằng Session mới để kiểm chứng dữ liệu thật trong DB.
            } catch (RuntimeException | Error failure) {
                rollback(transaction, failure);
                throw failure; // Lỗi thật không được coi là lỗi mô phỏng thành công.
            }
        }
    }

    private void resetSamples(String title) {
        System.out.println("\n=== " + title + ": RESET VỀ BỐN SINH VIÊN MẪU ===");
        // DEMO POINT: dùng nguyên reset() của Vy, không viết lại dữ liệu mẫu.
        // Reset không cam kết id quay về 1, 2, 3, 4.
        new DatabaseSeeder(factory).reset();
    }

    private Long sampleId(String email) {
        // Dùng findAll() của Vy để lấy id; CRUD không trộn thêm truy vấn HQL.
        return new DatabaseSeeder(factory).findAll().stream()
                .filter(student -> student.getEmail().equals(email))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Thiếu dữ liệu mẫu: " + email))
                .getId();
    }

    private static Student requireStudent(Session session, Long id) {
        Student student = session.find(Student.class, id);
        if (student == null) {
            throw new IllegalArgumentException("Không tìm thấy Student id=" + id);
        }
        return student;
    }

    private static void rollback(Transaction transaction, Throwable failure) {
        try {
            if (transaction.isActive()) {
                transaction.rollback();
            }
        } catch (RuntimeException rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
        }
    }

    private static void printStudent(String step, Student student) {
        System.out.printf("%s: id=%d, tên=%s, email=%s, tuổi=%d%n",
                step, student.getId(), student.getName(), student.getEmail(), student.getAge());
    }

    private static final class DemoRollbackException extends RuntimeException {
    }
}
