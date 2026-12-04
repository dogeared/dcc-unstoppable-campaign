package com.example.unstoppable.config;

import com.example.unstoppable.AppShell;
import com.vaadin.flow.server.PWA;
import jakarta.servlet.ServletContext;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

class DccPwaRegistryTest {

    @Test
    void keepsTheFullShortNameForAndroidAndIos() throws Exception {
        ServletContext servletContext = mock(ServletContext.class);
        PWA pwa = AppShell.class.getAnnotation(PWA.class);

        DccPwaRegistry registry = new DccPwaRegistry(pwa, servletContext);

        assertEquals(DccPwaRegistry.SHORT_NAME, registry.getPwaConfiguration().getShortName(),
                "iOS reads apple-mobile-web-app-title from the PWA configuration");
        JsonNode manifest = new ObjectMapper().readTree(registry.getManifestJson());
        assertEquals(DccPwaRegistry.SHORT_NAME, manifest.get("short_name").asString(),
                "Android uses manifest short_name under the launcher icon");
        assertEquals("Dungeon Crawler Carl: Unstoppable", manifest.get("name").asString(),
                "the full application name stays unchanged");
    }

    @Test
    void replacesOnlyTheShortNameInTheGeneratedManifest() {
        String generated = "{\"name\":\"Dungeon Crawler Carl: Unstoppable\","
                + "\"short_name\":\"DCC Unstoppa\",\"start_url\":\".\"}";

        String branded = DccPwaRegistry.withShortName(generated, DccPwaRegistry.SHORT_NAME);

        assertEquals("{\"name\":\"Dungeon Crawler Carl: Unstoppable\","
                        + "\"short_name\":\"DCC Unstoppable\",\"start_url\":\".\"}",
                branded);
    }
}
