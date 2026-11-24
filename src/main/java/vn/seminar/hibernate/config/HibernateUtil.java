package vn.seminar.hibernate.config;

import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import vn.seminar.hibernate.entity.Student;

public final class HibernateUtil {
    private HibernateUtil() {
    }

    public static SessionFactory buildSessionFactory() {
        // The caller builds this once and closes it when the application ends.
        return new Configuration()
                .configure("hibernate.cfg.xml")
                .addAnnotatedClass(Student.class)
                .buildSessionFactory();
    }
}
