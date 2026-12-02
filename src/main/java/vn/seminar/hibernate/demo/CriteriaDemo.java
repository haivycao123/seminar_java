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
    private final DemoConsole console;

    public CriteriaDemo(SessionFactory factory) {
        this(factory, new DemoConsole(false));
    }

    public CriteriaDemo(SessionFactory factory, DemoConsole console) {
        this.factory = factory;
        this.console = console;
    }

    public void run() {
        showAllWithCriteria();
        filterByAgeDemo();
        filterDynamicCombinedDemo();
        injectionDemo();
    }

    // ===== Các ví dụ trình bày độc lập: chỉ khác nhau ở bộ lọc người dùng nhập =====

    public List<Student> showAllWithCriteria() {
        return present("CRITERIA API: KHÔNG NHẬP BỘ LỌC NÀO",
                null, null, null, false,
                "Không có Predicate nào nên SQL không có mệnh đề WHERE.",
                "Người dùng bấm Tìm mà để trống: trả về tất cả, sắp theo tuổi.");
    }

    public List<Student> filterByAgeDemo() {
        return present("CRITERIA API: CHỈ LỌC THEO TUỔI",
                null, 21, null, true,
                "Chỉ minAge có giá trị nên chỉ thêm đúng 1 Predicate.",
                "name, maxAge bị bỏ qua: không lo thừa/thiếu WHERE, AND.");
    }

    public List<Student> filterDynamicCombinedDemo() {
        return present("CRITERIA API: KẾT HỢP NHIỀU BỘ LỌC",
                "n", 20, 22, false,
                "3 Predicate được ghép bằng AND trong query.where(...).",
                "Cùng một hàm search() cho mọi tổ hợp bộ lọc.");
    }

    public List<Student> injectionDemo() {
        return present("CRITERIA API: THỬ SQL INJECTION",
                "' or 1=1 --", null, null, false,
                "Chuỗi độc hại chỉ là GIÁ TRỊ của tham số, không thành lệnh SQL.",
                "Kết quả 0 dòng: không lộ dữ liệu. Xem SQL với --sql (dấu ?).");
    }

    private List<Student> present(String title, String nameKeyword, Integer minAge, Integer maxAge,
                                  boolean sortByAgeDesc, String... points) {
        console.title(title);
        console.section("BỘ LỌC NGƯỜI DÙNG NHẬP");
        console.value("name  ", nameKeyword == null ? "null" : "\"" + nameKeyword + "\"");
        console.value("minAge", minAge);
        console.value("maxAge", maxAge);
        console.value("sort  ", sortByAgeDesc ? "tuổi giảm dần" : "tuổi tăng dần");

        List<String[]> trace = new ArrayList<>();
        List<Student> students;
        var sql = console.captureSql();
        try (sql) {
            students = search(nameKeyword, minAge, maxAge, sortByAgeDesc, trace);
        }

        console.section("PREDICATE ĐƯỢC THÊM (+) / BỎ QUA (-)");
        for (String[] step : trace) {
            console.step(step[0].equals("+"), step[1]);
        }
        console.sql(sql);
        console.section("KẾT QUẢ");
        console.students(students);
        console.points(points);
        console.success();
        return students;
    }

    /**
     * Lọc sinh viên với các tiêu chí tùy chọn (null hoặc rỗng sẽ được bỏ qua).
     */
    public List<Student> search(String nameKeyword, Integer minAge, Integer maxAge, boolean sortByAgeDesc) {
        return search(nameKeyword, minAge, maxAge, sortByAgeDesc, null);
    }

    /** trace (có thể null) ghi lại đúng các Predicate đã thêm/bỏ qua để in ra màn hình. */
    private List<Student> search(String nameKeyword, Integer minAge, Integer maxAge,
                                 boolean sortByAgeDesc, List<String[]> trace) {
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
                    note(trace, true, "name   : cb.like(cb.lower(root.get(\"name\")), \"" + pattern + "\")");
                } else {
                    note(trace, false, "name   : " + (nameKeyword == null ? "null" : "rỗng") + " → bỏ qua");
                }

                if (minAge != null) {
                    predicates.add(cb.greaterThanOrEqualTo(root.get("age"), minAge));
                    note(trace, true, "minAge : cb.greaterThanOrEqualTo(root.get(\"age\"), " + minAge + ")");
                } else {
                    note(trace, false, "minAge : null → bỏ qua");
                }

                if (maxAge != null) {
                    predicates.add(cb.lessThanOrEqualTo(root.get("age"), maxAge));
                    note(trace, true, "maxAge : cb.lessThanOrEqualTo(root.get(\"age\"), " + maxAge + ")");
                } else {
                    note(trace, false, "maxAge : null → bỏ qua");
                }

                if (!predicates.isEmpty()) {
                    query.where(predicates.toArray(Predicate[]::new));
                    note(trace, true, "query.where(" + predicates.size() + " Predicate)  → ghép bằng AND");
                } else {
                    note(trace, false, "query.where(...) không gọi → SQL không có WHERE");
                }

                query.orderBy(
                        sortByAgeDesc ? cb.desc(root.get("age")) : cb.asc(root.get("age")),
                        cb.asc(root.get("id"))
                );
                note(trace, true, "query.orderBy(cb." + (sortByAgeDesc ? "desc" : "asc")
                        + "(root.get(\"age\")), cb.asc(root.get(\"id\")))");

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

    private static void note(List<String[]> trace, boolean applied, String text) {
        if (trace != null) {
            trace.add(new String[]{applied ? "+" : "-", text});
        }
    }
}
