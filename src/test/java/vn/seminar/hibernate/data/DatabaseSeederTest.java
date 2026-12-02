package vn.seminar.hibernate.data;

import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.seminar.hibernate.entity.Student;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatabaseSeederTest {
    private SessionFactory factory;
    private DatabaseSeeder seeder;

    @BeforeEach
    void createIsolatedDatabase() {
        factory = new Configuration()
                .configure()
                .addAnnotatedClass(Student.class)
                .setProperty("hibernate.connection.url", "jdbc:h2:mem:test_" + UUID.randomUUID())
                .setProperty("hibernate.hbm2ddl.auto", "create-drop")
                .setProperty("hibernate.show_sql", "false")
                .buildSessionFactory();
        seeder = new DatabaseSeeder(factory);
    }

    @AfterEach
    void closeDatabase() {
        if (factory != null) {
            factory.close();
        }
    }

    @Test
    void initializationCreatesExactSamplesAndDoesNotDuplicateThem() {
        assertTrue(seeder.seedIfEmpty());
        assertSampleData();
        List<Long> originalIds = seeder.findAll().stream().map(Student::getId).toList();

        assertFalse(seeder.seedIfEmpty());

        assertSampleData();
        assertEquals(originalIds, seeder.findAll().stream().map(Student::getId).toList());
    }

    @Test
    void initializationPreservesANonemptyTableEvenWithOnlyOneStudent() {
        factory.inTransaction(session -> session.persist(new Student("Linh", "linh@demo.test", 21)));

        assertFalse(seeder.seedIfEmpty());

        assertEquals(List.of("Linh|linh@demo.test|21"), snapshot());
    }

    @Test
    void listingDoesNotSeedAnEmptyTable() {
        assertTrue(seeder.findAll().isEmpty());
        assertTrue(seeder.findAll().isEmpty());
    }

    @Test
    void resetRestoresSamplesAfterChangesAndRepeatedResets() {
        seeder.seedIfEmpty();
        factory.inTransaction(session -> {
            Student an = session.createQuery("from Student where email = :email", Student.class)
                    .setParameter("email", "an@demo.test").getSingleResult();
            an.setEmail("an.changed@demo.test");
            session.createMutationQuery("delete from Student where email = :email")
                    .setParameter("email", "chi@demo.test").executeUpdate();
            session.persist(new Student("Linh", "linh@demo.test", 21));
        });

        seeder.reset();
        assertSampleData();
        seeder.reset();
        assertSampleData();
        assertEquals(List.of(1L, 2L, 3L, 4L), seeder.findAll().stream().map(Student::getId).toList());

        // Bản ghi thêm sau reset nhận id tiếp theo là 5, không trùng khóa với mẫu.
        Student added = new Student("Linh", "linh@demo.test", 21);
        factory.inTransaction(session -> session.persist(added));
        assertEquals(5L, added.getId());
    }

    @Test
    void failedResetRollsBackDeletionAndPartialInserts() {
        factory.inTransaction(session -> session.persist(new Student("Linh", "linh@demo.test", 21)));
        // The constraint rejects the third sample after DELETE and two INSERTs.
        // It is installed before reset, in its own setup transaction.
        factory.inTransaction(session -> session.createNativeMutationQuery(
                "alter table students add constraint reject_chi check (full_name <> 'Chi')")
                .executeUpdate());
        List<String> before = snapshot();
        List<Long> originalIds = seeder.findAll().stream().map(Student::getId).toList();

        assertThrows(RuntimeException.class, seeder::reset);

        assertEquals(before, snapshot());
        assertEquals(originalIds, seeder.findAll().stream().map(Student::getId).toList());
    }

    private void assertSampleData() {
        assertEquals(List.of("An|an@demo.test|20", "Bình|binh@demo.test|22",
                "Chi|chi@demo.test|19", "Dũng|dung@demo.test|24"), snapshot());
        seeder.findAll().forEach(student -> assertNotNull(student.getId()));
    }

    private List<String> snapshot() {
        return seeder.findAll().stream()
                .map(student -> student.getName() + "|" + student.getEmail() + "|" + student.getAge())
                .toList();
    }
}
