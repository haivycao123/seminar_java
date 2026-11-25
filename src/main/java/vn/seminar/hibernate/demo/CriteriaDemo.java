package vn.seminar.hibernate.demo;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import vn.seminar.hibernate.entity.Student;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Minh họa JPA Criteria API trong Hibernate 7+ để lọc động (dynamic query)
 * mà không cần ghép chuỗi HQL thủ công.
 */
public final class CriteriaDemo {
    private final SessionFactory factory;

    public CriteriaDemo(SessionFactory factory) {
        this.factory = factory;
    }

    public void run() {
        System.out.println("\n=== CRITERIA API (LỌC ĐỘNG) ===");
        showAllWithCriteria();
        filterByAgeDemo();
        filterDynamicCombinedDemo();
    }

    // ===== Các hàm trình bày độc lập =====
    public void showAllWithCriteria() {
        List<Student> results = search(null, null, null, false);
        printStudents("1. Không truyền bộ lọc (tương đương SELECT ALL, order by age ASC)", results);
    }

    public void filterByAgeDemo() {
        List<Student> results = search(null, 21, null, true);
        printStudents("2. Chỉ truyền minAge = 21, sắp xếp tuổi giảm dần", results);
    }

    public void filterDynamicCombinedDemo() {
        List<Student> results = search("n", 20, 22, false);
        printStudents("3. Kết hợp động: tên chứa 'n' AND 20 <= age <= 22", results);
    }

    /**
     * Lọc sinh viên với các tiêu chí tùy chọn (null hoặc rỗng sẽ được bỏ qua).
     */
    public List<Student> search(String nameKeyword, Integer minAge, Integer maxAge, boolean sortByAgeDesc) {
        try (Session session = factory.openSession()) {
            Transaction transaction = session.beginTransaction();
            try {
                session.setDefaultReadOnly(true);

                // 1. CriteriaBuilder
                CriteriaBuilder cb = session.getCriteriaBuilder();

                // 2. CriteriaQuery<Student>
                CriteriaQuery<Student> query = cb.createQuery(Student.class);

                // 3. Root<Student>
                Root<Student> root = query.from(Student.class);

                // 4. Danh sách Predicate động
                List<Predicate> predicates = new ArrayList<>();

                if (nameKeyword != null && !nameKeyword.isBlank()) {
                    String pattern = "%" + nameKeyword.trim().toLowerCase(Locale.ROOT) + "%";
                    predicates.add(cb.like(cb.lower(root.get("name")), pattern));
                }

                if (minAge != null) {
                    predicates.add(cb.greaterThanOrEqualTo(root.get("age"), minAge));
                }

                if (maxAge != null) {
                    predicates.add(cb.lessThanOrEqualTo(root.get("age"), maxAge));
                }

                if (!predicates.isEmpty()) {
                    query.where(predicates.toArray(Predicate[]::new));
                }

                query.orderBy(
                        sortByAgeDesc ? cb.desc(root.get("age")) : cb.asc(root.get("age")),
                        cb.asc(root.get("id"))
                );

                List<Student> students = session.createQuery(query).getResultList();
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
