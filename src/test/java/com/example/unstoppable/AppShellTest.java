package com.example.unstoppable;

import com.vaadin.flow.server.PWA;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppShellTest {

    @Test
    void homeScreenLabelIsShortEnoughForLaunchers() {
        PWA pwa = AppShell.class.getAnnotation(PWA.class);

        assertEquals("DCCU", pwa.shortName());
        assertTrue(pwa.shortName().length() <= 12,
                "Vaadin and Android launchers both truncate longer short names");
        assertEquals("Dungeon Crawler Carl: Unstoppable", pwa.name(),
                "the full application name stays unchanged");
    }
}
