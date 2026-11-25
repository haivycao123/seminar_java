package vn.seminar.hibernate.demo;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import vn.seminar.hibernate.entity.Student;

import java.util.List;
import java.util.function.Function;

/** Câu HQL và giá trị truy vấn luôn hiện trực tiếp trong từng ví dụ. */
public final class HqlDemo {
    private final SessionFactory factory;
    private final DemoConsole console;

    public HqlDemo(SessionFactory factory) {
        this(factory, new DemoConsole(false));
    }

    public HqlDemo(SessionFactory factory, DemoConsole console) {
        this.factory = factory;
        this.console = console;
    }

    public void run() {
        showAllStudents();
        findStudentByName();
        findStudentsByCondition();
        sortStudents();
    }

    public List<Student> showAllStudents() {
        String hql = "select s from Student s order by s.id";
        console.title("HQL: SELECT ALL");
        console.section("HQL");
        console.code(hql);
        List<Student> students;
        var sql = console.captureSql();
        try (sql) {
            students = readInTransaction(session -> session.createQuery(hql, Student.class).getResultList());
        }
        console.sql(sql);
        console.section("KẾT QUẢ");
        console.students(students);
        console.points("Student là tên entity, không phải tên bảng students.");
        console.success();
        return students;
    }

    public List<Student> findStudentByName() {
        String hql = "select s from Student s where s.name = :name order by s.id";
        console.title("HQL: NAMED PARAMETER");
        console.section("HQL");
        console.code(hql);
        List<Student> students;
        var sql = console.captureSql();
        try (sql) {
            students = readInTransaction(session -> {
                var query = session.createQuery(hql, Student.class)
                        .setParameter("name", "An"); // Tìm đúng tên An ngay tại đây.
                console.parameters(query, "name");
                return query.getResultList();
            });
        }
        console.sql(sql);
        console.section("KẾT QUẢ");
        console.students(students);
        console.points("name là thuộc tính Java; cột database tương ứng là full_name.",
                "setParameter() truyền giá trị vào :name, không nối chuỗi HQL.");
        console.success();
        return students;
    }

    public List<Student> findStudentsByCondition() {
        String hql = """
                select s from Student s
                where s.age >= :minAge and s.age <= :maxAge
                order by s.age desc, s.name asc, s.id asc""";
        console.title("HQL: ĐIỀU KIỆN VÀ SẮP XẾP");
        console.section("HQL");
        console.code(hql);
        List<Student> students;
        var sql = console.captureSql();
        try (sql) {
            students = readInTransaction(session -> {
                var query = session.createQuery(hql, Student.class)
                        .setParameter("minAge", 21) // Tuổi từ 21...
                        .setParameter("maxAge", 24); // ...đến 24, giảm dần.
                console.parameters(query, "minAge", "maxAge");
                return query.getResultList();
            });
        }
        console.sql(sql);
        console.section("KẾT QUẢ");
        console.students(students);
        console.points("Kết hợp WHERE với named parameter và ORDER BY.",
                "HQL truy vấn entity Student và các thuộc tính Java.");
        console.success();
        return students;
    }

    public List<Student> sortStudents() {
        String hql = "select s from Student s order by s.age asc, s.id asc";
        console.title("HQL: SẮP XẾP THEO TUỔI");
        console.section("HQL");
        console.code(hql);
        List<Student> students;
        var sql = console.captureSql();
        try (sql) {
            students = readInTransaction(session -> session.createQuery(hql, Student.class).getResultList());
        }
        console.sql(sql);
        console.section("KẾT QUẢ");
        console.students(students);
        console.points("Tuổi tăng dần; id phụ giúp thứ tự ổn định khi trùng tuổi.");
        console.success();
        return students;
    }

    private List<Student> readInTransaction(Function<Session, List<Student>> query) {
        // Chỉ gom vòng đời Session/transaction, không giấu câu HQL hay giá trị lọc.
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
}
