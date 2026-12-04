package com.example.unstoppable.config;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import com.vaadin.flow.server.PWA;
import com.vaadin.flow.server.PwaConfiguration;
import com.vaadin.flow.server.PwaRegistry;
import jakarta.servlet.ServletContext;

import java.io.IOException;

/**
 * PWA registry that keeps the full brand name under the home screen icon.
 *
 * <p>Vaadin truncates {@link PWA#shortName()} to 12 characters when it builds
 * {@link PwaConfiguration}, which turns "DCC Unstoppable" into "DCC Unstoppa".
 * The short name is what Android writes under the launcher icon and what Vaadin
 * puts in {@code apple-mobile-web-app-title} for iOS, so the generated manifest
 * and configuration both use the untruncated name instead.
 */
public class DccPwaRegistry extends PwaRegistry {

    /** The label shown under the home screen icon. */
    public static final String SHORT_NAME = "DCC Unstoppable";

    private final PwaConfiguration configuration;

    public DccPwaRegistry(PWA pwa, ServletContext servletContext) throws IOException {
        super(pwa, servletContext);
        this.configuration = new DccPwaConfiguration(pwa);
    }

    @Override
    public PwaConfiguration getPwaConfiguration() {
        return configuration;
    }

    @Override
    public String getManifestJson() {
        return withShortName(super.getManifestJson(), SHORT_NAME);
    }

    /**
     * Replaces the manifest's {@code short_name} without disturbing the rest of
     * the generated document.
     */
    static String withShortName(String manifestJson, String shortName) {
        try {
            ObjectNode manifest = (ObjectNode) new ObjectMapper().readTree(manifestJson);
            manifest.put("short_name", shortName);
            return manifest.toString();
        } catch (JacksonException exception) {
            throw new IllegalStateException("Vaadin generated an invalid PWA manifest", exception);
        }
    }

    private static final class DccPwaConfiguration extends PwaConfiguration {

        private DccPwaConfiguration(PWA pwa) {
            super(pwa);
        }

        @Override
        public String getShortName() {
            return SHORT_NAME;
        }
    }
}
