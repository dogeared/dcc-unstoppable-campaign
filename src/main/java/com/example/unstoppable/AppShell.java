package com.example.unstoppable;

import com.vaadin.flow.component.dependency.JsModule;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.page.AppShellConfigurator;
import com.vaadin.flow.component.page.Inline;
import com.vaadin.flow.component.page.Push;
import com.vaadin.flow.server.AppShellSettings;
import com.vaadin.flow.server.LoadDependenciesOnStartup;
import com.vaadin.flow.server.PWA;
import com.vaadin.flow.theme.lumo.Lumo;

@Push
@StyleSheet(Lumo.STYLESHEET)
@StyleSheet("styles/unstoppable.css")
@JsModule("./scripts/unstoppable.js")
/*
 * The service worker caches the standalone offline page and its assets. The
 * page talks to /api/offline so session edits still work without a connection.
 * scripts/theme.js is shared with the offline page so both surfaces resolve the
 * stored light/dark choice the same way.
 */
@PWA(
        name = "Dungeon Crawler Carl: Unstoppable",
        shortName = "DCCU",
        description = "Track floors, defeats, achievements, and benefits for your "
                + "Dungeon Crawler Carl: Unstoppable campaign.",
        startPath = "/campaigns",
        offlinePath = "offline.html",
        offlineResources = {"scripts/theme.js", "offline/offline.js", "offline/offline.css"},
        iconPath = "icons/icon.png",
        themeColor = "#080b0e",
        backgroundColor = "#080b0e",
        display = "standalone")
// Load every route's web components up front. Direct visits to lazy routes
// such as /campaigns otherwise render server-side content before the matching
// frontend chunk has loaded, so components like vaadin-dialog stay
// unregistered and their executeJs calls fail with "reading 'overlay'".
@LoadDependenciesOnStartup
public class AppShell implements AppShellConfigurator {

    @Override
    public void configurePage(AppShellSettings settings) {
        // Run the theme bootstrap before any other head content so the first
        // paint already uses the stored theme instead of flashing dark.
        settings.addInlineFromFile(Inline.Position.PREPEND,
                "META-INF/resources/scripts/theme.js", Inline.Wrapping.JAVASCRIPT);
    }
}
