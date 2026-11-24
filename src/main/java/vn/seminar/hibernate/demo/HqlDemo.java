package vn.seminar.hibernate.demo;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import vn.seminar.hibernate.entity.Student;

import java.util.List;
import java.util.function.Function;

/** HQL chỉ đọc dữ liệu; không phụ thuộc id mẫu cố định. */
public final class HqlDemo {
    private final SessionFactory factory;

    public HqlDemo(SessionFactory factory) {
        this.factory = factory;
    }

    public void run() {
        System.out.println("\n=== HQL ===");
        showAllStudents();
        findStudentByName();
        findStudentsByCondition();
        sortStudents();
        System.out.println("Sau reset của Vy: lọc tên có An; tuổi 21..24 có Dũng (24), Bình (22).");
    }

    // ===== Các hàm trình bày độc lập; chỉ đọc, không tự reset dữ liệu =====
    public void showAllStudents() {
        printStudents("1. SELECT ALL, order by id", selectAll());
    }

    public void findStudentByName() {
        printStudents("2. WHERE name = :name, named parameter An", findByName("An"));
    }

    public void findStudentsByCondition() {
        printStudents("3. Điều kiện tuổi 21..24, order by tuổi giảm dần",
                findByAgeRange(21, 24));
    }

    public void sortStudents() {
        printStudents("4. ORDER BY: toàn bộ sinh viên theo tuổi tăng dần", sortByAge());
    }

    public List<Student> selectAll() {
        return readInTransaction(session -> session.createQuery(
                // DEMO POINT: Student là tên ENTITY, không phải bảng students.
                "select s from Student s order by s.id", Student.class)
                .getResultList());
    }

    public List<Student> findByName(String name) {
        return readInTransaction(session -> session.createQuery(
                // DEMO POINT: name là thuộc tính Java, cột DB tương ứng là full_name.
                "select s from Student s where s.name = :name order by s.id", Student.class)
                // :name là named parameter; bind giá trị thay vì nối chuỗi HQL.
                .setParameter("name", name)
                .getResultList());
    }

    // Giữ truy vấn email từ phiên bản trước để code đang dùng không bị ảnh hưởng.
    public List<Student> findByEmail(String email) {
        return readInTransaction(session -> session.createQuery(
                "select s from Student s where s.email = :email", Student.class)
                // DEMO POINT: bind giá trị vào named parameter, không nối chuỗi HQL.
                .setParameter("email", email)
                .getResultList());
    }

    public List<Student> findByAgeRange(int minAge, int maxAge) {
        return readInTransaction(session -> session.createQuery(
                // DEMO POINT: truy vấn thuộc tính Java s.name, không dùng full_name.
                // Kết hợp AND và ORDER BY; thêm name/id để thứ tự ổn định khi trùng tuổi.
                "select s from Student s where s.age >= :minAge and s.age <= :maxAge "
                        + "order by s.age desc, s.name asc, s.id asc", Student.class)
                .setParameter("minAge", minAge)
                .setParameter("maxAge", maxAge)
                .getResultList());
    }

    public List<Student> sortByAge() {
        return readInTransaction(session -> session.createQuery(
                // DEMO POINT: ORDER BY độc lập với WHERE; id phụ để ổn định thứ tự.
                "select s from Student s order by s.age asc, s.id asc", Student.class)
                .getResultList());
    }

    private List<Student> readInTransaction(Function<Session, List<Student>> query) {
        // Gom vòng đời Session/transaction để các ví dụ tập trung vào HQL.
        try (Session session = factory.openSession()) {
            Transaction transaction = session.beginTransaction();
            try {
                session.setDefaultReadOnly(true);
                List<Student> students = query.apply(session);
                transaction.commit();
                return students;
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

    private static void printStudents(String title, List<Student> students) {
        System.out.println("\n" + title);
        for (Student student : students) {
            System.out.printf("id=%d | %s | %s | tuổi=%d%n",
                    student.getId(), student.getName(), student.getEmail(), student.getAge());
        }
        System.out.println("Số kết quả: " + students.size());
    }
}
