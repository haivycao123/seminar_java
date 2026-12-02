package vn.seminar.hibernate.demo;

import org.hibernate.SessionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import vn.seminar.hibernate.config.HibernateUtil;
import vn.seminar.hibernate.data.DatabaseSeeder;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DemoConsoleTest {
    private SessionFactory factory;
    private DemoConsole console;
    private ByteArrayOutputStream output;

    private void openDatabase(boolean showSql) {
        output = new ByteArrayOutputStream();
        console = new DemoConsole(showSql, new PrintStream(output, true, StandardCharsets.UTF_8));
        factory = HibernateUtil.buildSessionFactory(configuration -> {
            configuration.setProperty("hibernate.connection.url", "jdbc:h2:mem:console_" + UUID.randomUUID());
            configuration.setProperty("hibernate.hbm2ddl.auto", "create-drop");
            configuration.setProperty("hibernate.show_sql", "false");
            configuration.setStatementInspector(console);
        });
        new DatabaseSeeder(factory).seedIfEmpty();
    }

    @AfterEach
    void closeDatabase() {
        if (factory != null) {
            factory.close();
        }
    }

    @Test
    void sqlModeShowsOnlyTheActualReadAndUpdateNotResetOrVerification() {
        openDatabase(true);
        new CrudDemo(factory, console).runUpdateDemo();

        String text = output.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("student.setAge(21);"));
        List<String> anRows = text.lines()
                .filter(line -> line.matches("\\s*│\\s*\\d+\\s*│\\s*An\\s*│\\s*an@demo\\.test\\s*│\\s*\\d+\\s*│"))
                .toList();
        assertEquals(2, anRows.size());
        assertTrue(anRows.get(0).matches(".*│\\s*20\\s*│"));
        assertTrue(anRows.get(1).matches(".*│\\s*21\\s*│"));
        assertTrue(text.contains("Số bản ghi hiển thị: 4."));
        for (String email : List.of("binh@demo.test", "chi@demo.test", "dung@demo.test")) {
            assertEquals(2, text.lines().filter(line -> line.contains(email)).count());
        }
        assertTrue(text.contains("KẾT QUẢ: THÀNH CÔNG"));
        List<String> sql = sqlLines(text);
        assertEquals(2, sql.size());
        assertTrue(sql.get(0).startsWith("select "));
        assertTrue(sql.get(1).startsWith("update students"));
        assertFalse(text.contains("insert into"));
        assertFalse(text.contains("delete from"));
        assertEquals(21, new DatabaseSeeder(factory).findAll().getFirst().getAge());
    }

    @Test
    void compactHqlPrintsBoundValuesAndOnlyFilteredRowsInUtf8() {
        openDatabase(false);
        var students = new HqlDemo(factory, console).findStudentsByCondition();

        assertEquals(List.of("Dũng", "Bình"), students.stream().map(s -> s.getName()).toList());
        String text = output.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("minAge = 21"));
        assertTrue(text.contains("maxAge = 24"));
        assertTrue(text.contains("Dũng"));
        assertTrue(text.contains("Bình"));
        assertTrue(text.contains("Tìm thấy: 2 sinh viên."));
        assertFalse(text.contains("an@demo.test"));
        assertFalse(text.contains("chi@demo.test"));
        assertFalse(text.contains("SQL THỰC TẾ"));
        assertFalse(text.contains("\uFFFD"));
        assertFalse(text.contains("\u001B["), "Test dùng PrintStream riêng nên không có mã màu.");
    }

    @Test
    void entityManagerComparisonExecutesOneReadPerApiAndPreservesData() {
        openDatabase(true);
        var before = new DatabaseSeeder(factory).findAll().stream().map(s -> s.getId()).toList();
        new EntityManagerDemo(factory, console).run();

        String text = output.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("HIBERNATE SESSION"));
        assertTrue(text.contains("JPA ENTITYMANAGER"));
        assertTrue(text.contains("Cùng ID, tên, email và tuổi: KHỚP"));
        assertEquals(2, sqlLines(text).size());
        assertTrue(sqlLines(text).stream().allMatch(sql -> sql.startsWith("select ")));
        assertEquals(before, new DatabaseSeeder(factory).findAll().stream().map(s -> s.getId()).toList());
    }

    @Test
    void databaseFailureDoesNotPrintSuccessAndSqlCaptureIsReleased() {
        openDatabase(true);
        factory.inTransaction(session -> session.createNativeMutationQuery(
                "alter table students add constraint reject_age_21 check (age <> 21)").executeUpdate());

        assertThrows(RuntimeException.class, () -> new CrudDemo(factory, console).runUpdateDemo());
        assertFalse(output.toString(StandardCharsets.UTF_8).contains("KẾT QUẢ: THÀNH CÔNG"));
        assertEquals(20, new DatabaseSeeder(factory).findAll().getFirst().getAge());
        output.reset();
        new CrudDemo(factory, console).runReadDemo();
        assertEquals(1, sqlLines(output.toString(StandardCharsets.UTF_8)).size());
    }

    @Test
    void emptyHqlResultsShowZeroInsteadOfAnExpectedSampleList() {
        openDatabase(false);
        factory.inTransaction(session -> session.createMutationQuery("delete from Student").executeUpdate());

        assertTrue(new HqlDemo(factory, console).findStudentByName().isEmpty());
        String text = output.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("Tìm thấy: 0 sinh viên."));
        assertFalse(text.contains("an@demo.test"));
    }

    @Test
    void criteriaShowsSkippedFiltersAndTreatsInjectionAsAValue() {
        openDatabase(true);
        var criteria = new CriteriaDemo(factory, console);

        assertEquals(List.of("Dũng", "Bình"), criteria.filterByAgeDemo().stream().map(s -> s.getName()).toList());
        String text = output.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("+ minAge : cb.greaterThanOrEqualTo(root.get(\"age\"), 21)"));
        assertTrue(text.contains("- name   : null → bỏ qua"));
        assertTrue(text.contains("- maxAge : null → bỏ qua"));
        assertTrue(text.contains("Tìm thấy: 2 sinh viên."));
        assertEquals(1, sqlLines(text).size());

        output.reset();
        assertTrue(criteria.injectionDemo().isEmpty());
        text = output.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("Tìm thấy: 0 sinh viên."));
        List<String> sql = sqlLines(text);
        assertEquals(1, sql.size());
        assertTrue(sql.getFirst().startsWith("select "));
        assertEquals(4, new DatabaseSeeder(factory).findAll().size());
    }

    /** Dòng đầu của mỗi câu SQL (đánh số); các dòng ngắt từ khóa phía sau không tính. */
    private static List<String> sqlLines(String text) {
        return text.lines().filter(line -> line.matches("\\s*\\d+\\. .*"))
                .map(line -> line.strip().replaceFirst("^\\d+\\. ", "")).toList();
    }
}
