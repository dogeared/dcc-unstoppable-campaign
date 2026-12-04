package com.example.unstoppable.ui;

import com.vaadin.flow.component.UI;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Lets the browser fetch and cache the current campaign for the standalone
 * offline page. The fetch goes through the same session-authenticated JSON API
 * the offline page syncs to, so the cached shape matches what sync returns.
 */
@Component
public class OfflineCache {

    private static final Logger log = LoggerFactory.getLogger(OfflineCache.class);

    public void remember(UUID campaignId, String subject) {
        UI ui = UI.getCurrent();
        if (ui == null) {
            return;
        }
        try {
            ui.getPage().executeJs("window.Unstoppable.rememberSheet($0, $1)",
                    campaignId.toString(), subject);
        } catch (RuntimeException exception) {
            // Caching is best effort; never break the sheet because the browser
            // is offline or IndexedDB is unavailable.
            log.debug("Could not cache campaign {} for offline use", campaignId, exception);
        }
    }
}
