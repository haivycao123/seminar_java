package vn.seminar.hibernate.demo;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import vn.seminar.hibernate.data.DatabaseSeeder;
import vn.seminar.hibernate.entity.Student;

/** Cùng một thao tác READ bằng Session của Hibernate và EntityManager chuẩn JPA. */
public final class EntityManagerDemo {
    private final SessionFactory factory;

    public EntityManagerDemo(SessionFactory factory) {
        this.factory = factory;
    }

    public void run() {
        System.out.println("\n=== HIBERNATE SESSION vs JPA ENTITYMANAGER ===");
        // Lấy id đang tồn tại, không giả định id luôn là 1.
        Long id = new DatabaseSeeder(factory).findAll().stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Bảng rỗng; hãy chạy init hoặc reset."))
                .getId();
        // Hai ví dụ nhận CÙNG id, cùng entity, cùng DB và đều chỉ đọc.
        printStudent("Hibernate Session", sessionExample(id));
        printStudent("JPA EntityManager", entityManagerExample(id));
        System.out.println("Session là API riêng của Hibernate; EntityManager là API chuẩn JPA.");
        System.out.println("Hibernate là JPA provider trong cả hai ví dụ này.");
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

    private static void printStudent(String api, Student student) {
        if (student == null) {
            System.out.println(api + ": không tìm thấy sinh viên.");
            return;
        }
        System.out.printf("%s: id=%d | %s | %s | tuổi=%d%n",
                api, student.getId(), student.getName(), student.getEmail(), student.getAge());
    }
}
