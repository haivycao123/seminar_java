package vn.seminar.hibernate.demo;

import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.seminar.hibernate.data.DatabaseSeeder;
import vn.seminar.hibernate.entity.Student;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Kiểm chứng trên H2 in-memory riêng, không đụng file database trình bày. */
class HibernateDemoTest {
    private SessionFactory factory;
    private DatabaseSeeder seeder;
    private CrudDemo crud;

    @BeforeEach
    void createIsolatedDatabase() {
        factory = new Configuration()
                .configure()
                .addAnnotatedClass(Student.class)
                .setProperty("hibernate.connection.url", "jdbc:h2:mem:demo_" + UUID.randomUUID())
                .setProperty("hibernate.hbm2ddl.auto", "create-drop")
                .setProperty("hibernate.show_sql", "false")
                .setProperty("hibernate.generate_statistics", "true")
                .setProperty("hibernate.session.events.log", "false")
                .buildSessionFactory();
        seeder = new DatabaseSeeder(factory);
        seeder.seedIfEmpty();
        crud = new CrudDemo(factory);
    }

    @AfterEach
    void closeDatabase() {
        if (factory != null) {
            factory.close();
        }
    }

    @Test
    void crudCommitsChangesVisibleFromNewSessions() {
        Long id = crud.create("Sinh viên Demo", "demo.test@demo.test", 20);
        assertEquals("Sinh viên Demo", crud.read(id).getName());

        crud.updateAge(id, 21);
        assertEquals(21, crud.read(id).getAge());

        crud.delete(id);
        assertNull(crud.read(id));
        assertEquals(4, seeder.findAll().size());
    }

    @Test
    void rollbackUndoesAnUpdateThatWasActuallyFlushed() {
        Long id = crud.create("Sinh viên Demo", "rollback@demo.test", 21);
        factory.getStatistics().clear();

        crud.rollbackAgeChange(id, 99);

        // Không chỉ bỏ thay đổi trong bộ nhớ: Hibernate đã thực thi UPDATE.
        assertEquals(1, factory.getStatistics().getEntityUpdateCount());
        assertEquals(21, crud.read(id).getAge());
    }

    @Test
    void realDatabaseFailureIsRethrownAndRolledBack() {
        Long id = crud.create("Sinh viên Demo", "failure@demo.test", 21);
        factory.inTransaction(session -> session.createNativeMutationQuery(
                "alter table students add constraint reject_age_99 check (age <> 99)")
                .executeUpdate());

        // Lỗi thật ở flush không được nuốt bởi nhánh bắt lỗi mô phỏng.
        assertThrows(RuntimeException.class, () -> crud.rollbackAgeChange(id, 99));
        assertEquals(21, crud.read(id).getAge());
        assertThrows(RuntimeException.class, () -> crud.updateAge(id, 99));
        assertEquals(21, crud.read(id).getAge());
    }

    @Test
    void hqlFiltersBindsParametersAndOrdersByAgeDescending() {
        HqlDemo hql = new HqlDemo(factory);
        assertEquals(List.of("An", "Bình", "Chi", "Dũng"), names(hql.selectAll()));
        assertEquals(List.of("An"), names(hql.findByEmail("an@demo.test")));
        assertEquals(List.of("An"), names(hql.findByName("An")));
        assertTrue(hql.findByName("' or 1=1 --").isEmpty());
        assertTrue(hql.findByEmail("' or 1=1 --").isEmpty());
        assertEquals(List.of("Dũng", "Bình"), names(hql.findByAgeRange(21, 24)));
        assertEquals(List.of("Dũng"), names(hql.findByAgeRange(23, 24)));
        assertTrue(hql.findByAgeRange(30, 40).isEmpty());
        assertEquals(List.of("Chi", "An", "Bình", "Dũng"), names(hql.sortByAge()));
        assertEquals(4, seeder.findAll().size());
    }

    @Test
    void independentCrudDemosResetSamplesAndDoNotAssumeFixedIds() {
        // Tạo dữ liệu trước để id của mẫu mới không thể mặc định là 1, 2, 3, 4.
        crud.create("Khách", "existing@demo.test", 30);

        crud.runCreateDemo();
        assertEquals(5, seeder.findAll().size());
        assertFalse(seeder.findAll().stream().anyMatch(s -> s.getEmail().equals("existing@demo.test")));

        // READ phải tự reset, bỏ bản ghi demo CREATE trước đó.
        crud.runReadDemo();
        assertSamples();
        assertTrue(seeder.findAll().getFirst().getId() > 1);

        crud.runUpdateDemo();
        assertEquals(21, seeder.findAll().stream()
                .filter(s -> s.getEmail().equals("an@demo.test")).findFirst().orElseThrow().getAge());
        assertEquals(4, seeder.findAll().size());

        crud.runDeleteDemo();
        assertEquals(List.of("An", "Bình", "Chi"), names(seeder.findAll()));

        crud.runTransactionRollbackDemo();
        assertSamples();
        crud.runTransactionRollbackDemo();
        assertSamples();
    }

    @Test
    void bothApisReadTheSameStudentAndReturnNullForMissingIds() {
        Long id = seeder.findAll().getFirst().getId();
        EntityManagerDemo demo = new EntityManagerDemo(factory);
        List<String> before = snapshot();
        Student nativeResult = demo.sessionExample(id);
        Student jpaResult = demo.entityManagerExample(id);

        assertEquals(id, nativeResult.getId());
        assertEquals(id, jpaResult.getId());
        assertEquals(nativeResult.getName(), jpaResult.getName());
        assertEquals(nativeResult.getEmail(), jpaResult.getEmail());
        assertEquals(nativeResult.getAge(), jpaResult.getAge());
        assertNull(demo.sessionExample(Long.MAX_VALUE));
        assertNull(demo.entityManagerExample(Long.MAX_VALUE));
        assertFalse(factory.isClosed());
        assertEquals(before, snapshot());
    }

    @Test
    void missingStudentFailsWithoutChangingSamples() {
        assertNull(crud.read(Long.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> crud.updateAge(Long.MAX_VALUE, 21));
        assertThrows(IllegalArgumentException.class, () -> crud.delete(Long.MAX_VALUE));
        assertEquals(4, seeder.findAll().size());
    }

    @Test
    void criteriaBuildsDynamicPredicatesSafelyAndSortsResults() {
        CriteriaDemo criteria = new CriteriaDemo(factory);

        assertEquals(List.of("Chi", "An", "Bình", "Dũng"),
                names(criteria.search(null, null, null, false)));
        assertEquals(List.of("Dũng", "Bình"),
                names(criteria.search(null, 21, null, true)));
        assertEquals(List.of("An", "Bình"),
                names(criteria.search("n", 20, 22, false)));
        assertEquals(List.of("An"),
                names(criteria.search("  AN  ", null, null, false)));
        assertEquals(List.of("Chi", "An", "Bình", "Dũng"),
                names(criteria.search("   ", null, null, false)));
        assertTrue(criteria.search("' or 1=1 --", null, null, false).isEmpty());
        assertEquals(4, seeder.findAll().size());
    }

    @Test
    void presentationDemosAreRepeatableAndPreserveExistingRows() {
        // Dữ liệu người dùng thêm cũng phải được giữ nguyên, không chỉ bốn mẫu.
        crud.create("Khách", "existing@demo.test", 30);
        List<String> before = snapshot();
        List<Long> idsBefore = seeder.findAll().stream().map(Student::getId).toList();

        for (int attempt = 0; attempt < 2; attempt++) {
            crud.run();
            new HqlDemo(factory).run();
            new CriteriaDemo(factory).run();
            new EntityManagerDemo(factory).run();
            assertFalse(factory.isClosed());
            assertEquals(before, snapshot());
            assertEquals(idsBefore, seeder.findAll().stream().map(Student::getId).toList());
        }
    }

    private void assertSamples() {
        assertEquals(List.of("An|an@demo.test|20", "Bình|binh@demo.test|22",
                "Chi|chi@demo.test|19", "Dũng|dung@demo.test|24"), snapshot());
    }

    private static List<String> names(List<Student> students) {
        return students.stream().map(Student::getName).toList();
    }

    private List<String> snapshot() {
        return seeder.findAll().stream()
                .map(student -> student.getName() + "|" + student.getEmail() + "|" + student.getAge())
                .toList();
    }
}
