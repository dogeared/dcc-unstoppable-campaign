package org.springframework.session.jdbc;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.session.SaveMode;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.io.Serializable;
import java.sql.Connection;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Guards the session save mode that keeps a deployed Vaadin page (and the
 * login behind it) alive across requests.
 *
 * <p>Vaadin reads its {@code VaadinSession} attribute from the HTTP session and
 * then mutates that object in place instead of calling {@code setAttribute}
 * again. Spring Session's JDBC repository only re-serializes in-place
 * mutations when the attribute is marked dirty by a read, so the application
 * must run with {@link SaveMode#ON_GET_ATTRIBUTE}. {@link SaveMode#ALWAYS} looks
 * like the obvious choice but does not work here: the repository builds its
 * change set from the attribute names present when the {@code JdbcSession} is
 * constructed, which happens before the lazy attributes are attached. The
 * result was that every UIDL request saw a session without a UI and the browser
 * reloaded in a loop.
 *
 * <p>This test lives in Spring Session's package so it can drive the
 * package-private {@code JdbcSession} directly.
 */
class SessionPersistenceConfigTest {

    @Test
    void inPlaceMutationsSurviveAReadModifyWriteCycle() throws Exception {
        SaveMode saveMode = configuredSaveMode();
        DataSource dataSource = h2DataSource();
        createSchema(dataSource);

        DataSourceTransactionManager transactionManager = new DataSourceTransactionManager(dataSource);
        JdbcIndexedSessionRepository repository = new JdbcIndexedSessionRepository(
                new JdbcTemplate(dataSource), new TransactionTemplate(transactionManager));
        repository.setSaveMode(saveMode);

        JdbcIndexedSessionRepository.JdbcSession created = repository.createSession();
        Counter counter = new Counter();
        counter.value = 1;
        created.setAttribute("counter", counter);
        repository.save(created);

        // Simulate a later request: load the session, mutate the attribute
        // object in place, and save again without calling setAttribute.
        JdbcIndexedSessionRepository.JdbcSession loaded = repository.findById(created.getId());
        Counter loadedCounter = (Counter) loaded.getAttribute("counter");
        loadedCounter.value = 42;
        repository.save(loaded);

        JdbcIndexedSessionRepository.JdbcSession reloaded = repository.findById(created.getId());
        assertEquals(42, ((Counter) reloaded.getAttribute("counter")).value,
                "in-place session mutations must be persisted; check spring.session.jdbc.save-mode");
    }

    private static SaveMode configuredSaveMode() throws Exception {
        PropertySource<?> source = new YamlPropertySourceLoader()
                .load("application", new ClassPathResource("application.yml"))
                .getFirst();
        Object value = source.getProperty("spring.session.jdbc.save-mode");
        return SaveMode.valueOf(String.valueOf(value).replace('-', '_').toUpperCase());
    }

    private static DataSource h2DataSource() {
        org.h2.jdbcx.JdbcDataSource dataSource = new org.h2.jdbcx.JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:session-persistence;DB_CLOSE_DELAY=-1");
        dataSource.setUser("sa");
        return dataSource;
    }

    private static void createSchema(DataSource dataSource) throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            ScriptUtils.executeSqlScript(connection,
                    new ClassPathResource("org/springframework/session/jdbc/schema-h2.sql"));
        }
    }

    private static final class Counter implements Serializable {
        private int value;
    }
}
