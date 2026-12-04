package org.springframework.session.jdbc;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.session.SaveMode;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Guards the Spring Session save mode.
 *
 * <p>The Vaadin UI tree no longer lives in the HTTP session (see
 * {@code VaadinSessionStore}); only a small token, the security context and
 * Vaadin's lock are persisted, so serialization is cheap. The save mode still
 * matters: Spring Session only refreshes {@code last_accessed_time} and
 * {@code expiry_time} when an attribute is marked dirty. {@link
 * SaveMode#ON_SET_ATTRIBUTE} (the default) would therefore sign every user out
 * exactly 30 days after their first login, even if they use the app daily.
 * Reading the token on each request marks it dirty, which keeps the 30-day
 * window sliding.
 */
class SessionPersistenceConfigTest {

    @Test
    void configuredSaveModeKeepsTheThirtyDaySignInSliding() throws Exception {
        assertEquals(SaveMode.ON_GET_ATTRIBUTE, configuredSaveMode());
    }

    private static SaveMode configuredSaveMode() throws Exception {
        PropertySource<?> source = new YamlPropertySourceLoader()
                .load("application", new ClassPathResource("application.yml"))
                .getFirst();
        Object value = source.getProperty("spring.session.jdbc.save-mode");
        return SaveMode.valueOf(String.valueOf(value).replace('-', '_').toUpperCase());
    }
}
