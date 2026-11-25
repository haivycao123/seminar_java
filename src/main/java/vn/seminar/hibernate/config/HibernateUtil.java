package vn.seminar.hibernate.config;

import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import vn.seminar.hibernate.entity.Student;

import java.util.function.Consumer;

public final class HibernateUtil {
    private HibernateUtil() {
    }

    public static SessionFactory buildSessionFactory() {
        return buildSessionFactory(configuration -> { });
    }

    /** Cho phép demo tùy chỉnh hiển thị; lời gọi cũ vẫn dùng nguyên cấu hình XML. */
    public static SessionFactory buildSessionFactory(Consumer<Configuration> customize) {
        // The caller builds this once and closes it when the application ends.
        Configuration configuration = new Configuration()
                .configure("hibernate.cfg.xml")
                .addAnnotatedClass(Student.class);
        customize.accept(configuration);
        return configuration.buildSessionFactory();
    }
}
