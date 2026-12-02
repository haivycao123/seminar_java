package vn.seminar.hibernate.demo;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import vn.seminar.hibernate.data.DatabaseSeeder;
import vn.seminar.hibernate.entity.Student;

import java.util.Objects;

/** Cùng một thao tác READ bằng Session của Hibernate và EntityManager chuẩn JPA. */
public final class EntityManagerDemo {
    private final SessionFactory factory;
    private final DemoConsole console;

    public EntityManagerDemo(SessionFactory factory) {
        this(factory, new DemoConsole(false));
    }

    public EntityManagerDemo(SessionFactory factory, DemoConsole console) {
        this.factory = factory;
        this.console = console;
    }

    public void run() {
        console.title("SESSION VÀ ENTITYMANAGER");
        // Lấy id đang tồn tại, không giả định id luôn là 1.
        Long id = new DatabaseSeeder(factory).findAll().stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Bảng rỗng; hãy chạy init hoặc reset."))
                .getId();
        // Hai ví dụ nhận CÙNG id, cùng entity, cùng DB và đều chỉ đọc.
        console.info("Yêu cầu: Đọc cùng sinh viên có ID = " + id + ".");
        console.section("HIBERNATE SESSION");
        console.code("session.find(Student.class, id)");
        Student nativeResult;
        var sessionSql = console.captureSql();
        try (sessionSql) {
            nativeResult = sessionExample(id);
        }
        console.student(nativeResult);
        console.sql(sessionSql);

        console.section("JPA ENTITYMANAGER");
        console.code("entityManager.find(Student.class, id)");
        Student jpaResult;
        var jpaSql = console.captureSql();
        try (jpaSql) {
            jpaResult = entityManagerExample(id);
        }
        console.student(jpaResult);
        console.sql(jpaSql);

        // So sánh dữ liệu thật, không chỉ in sẵn kết luận "KHỚP".
        DemoConsole.require(nativeResult != null && jpaResult != null
                && Objects.equals(nativeResult.getId(), jpaResult.getId())
                && Objects.equals(nativeResult.getName(), jpaResult.getName())
                && Objects.equals(nativeResult.getEmail(), jpaResult.getEmail())
                && Objects.equals(nativeResult.getAge(), jpaResult.getAge()),
                "Hai API trả về dữ liệu khác nhau.");
        console.section("ĐỐI CHIẾU");
        console.info("Cùng ID, tên, email và tuổi: KHỚP");
        console.points("Session: API riêng của Hibernate.",
                "EntityManager: API chuẩn JPA.",
                "Hibernate là provider đang thực thi cả hai ví dụ.");
        console.success();
    }

    public Student sessionExample(Long id) {
        // 1. SessionFactory -> openSession(): API đặc thù của Hibernate.
        try (Session session = factory.openSession()) {
            // 2. Bắt đầu transaction bằng Hibernate Transaction.
            Transaction transaction = session.beginTransaction();
            try {
                // 3. DEMO POINT: cùng thao tác find(Student.class, id) với nhánh JPA.
                Student student = session.find(Student.class, id);
                // 4. Commit; 5. Session tự đóng bởi try-with-resources.
                transaction.commit();
                return student;
            } catch (RuntimeException | Error failure) {
                try {
                    if (transaction.isActive()) {
                        transaction.rollback();
                    }
                } catch (RuntimeException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
        }
    }

    public Student entityManagerExample(Long id) {
        // 1. EntityManagerFactory -> createEntityManager(): API chuẩn JPA.
        // DEMO POINT: SessionFactory cũng triển khai EntityManagerFactory.
        EntityManagerFactory entityManagerFactory = factory;
        try (EntityManager entityManager = entityManagerFactory.createEntityManager()) {
            // 2. Resource-local transaction bằng JPA EntityTransaction.
            EntityTransaction transaction = entityManager.getTransaction();
            transaction.begin();
            try {
                // 3. DEMO POINT: cùng class và id với session.find() phía trên.
                Student student = entityManager.find(Student.class, id);
                // 4. Commit; 5. EntityManager tự đóng bởi try-with-resources.
                transaction.commit();
                return student;
            } catch (RuntimeException | Error failure) {
                try {
                    if (transaction.isActive()) {
                        transaction.rollback();
                    }
                } catch (RuntimeException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
        }
        // Main đóng factory dùng chung. Bootstrap vẫn phụ thuộc HibernateUtil;
        // phần thao tác qua EntityManager phía trên dùng API Jakarta Persistence.
    }

}
