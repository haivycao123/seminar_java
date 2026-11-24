package vn.seminar.hibernate.data;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import vn.seminar.hibernate.entity.Student;

import java.util.List;
import java.util.function.Function;

public final class DatabaseSeeder {
    private final SessionFactory sessionFactory;

    public DatabaseSeeder(SessionFactory sessionFactory) {
        this.sessionFactory = sessionFactory;
    }

    /** Seeds only an empty students table; existing demo changes are preserved. */
    public boolean seedIfEmpty() {
        return inTransaction(session -> {
            Long count = session.createQuery("select count(s) from Student s", Long.class)
                    .getSingleResult();
            if (count != 0) {
                return false;
            }
            persistSamples(session);
            return true;
        });
    }

    /** Replaces every student with the four samples in a single transaction. */
    public void reset() {
        inTransaction(session -> {
            // A new Session avoids stale managed entities after this bulk delete.
            session.createMutationQuery("delete from Student").executeUpdate();
            persistSamples(session);
            return null;
        });
    }

    public List<Student> findAll() {
        return inTransaction(session -> {
            session.setDefaultReadOnly(true);
            return session.createQuery("select s from Student s order by s.id", Student.class)
                    .getResultList();
        });
    }

    private static void persistSamples(Session session) {
        // Always create fresh entities; generated IDs must start as null.
        session.persist(new Student("An", "an@demo.test", 20));
        session.persist(new Student("Bình", "binh@demo.test", 22));
        session.persist(new Student("Chi", "chi@demo.test", 19));
        session.persist(new Student("Dũng", "dung@demo.test", 24));
    }

    private <T> T inTransaction(Function<Session, T> work) {
        try (Session session = sessionFactory.openSession()) {
            Transaction transaction = session.beginTransaction();
            try {
                T result = work.apply(session);
                transaction.commit();
                return result;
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
