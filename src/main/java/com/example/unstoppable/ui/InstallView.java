package com.example.unstoppable.ui;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.ListItem;
import com.vaadin.flow.component.html.NativeButton;
import com.vaadin.flow.component.html.OrderedList;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouterLink;
import jakarta.annotation.security.PermitAll;

/**
 * Platform-specific instructions for adding the app to a phone, tablet, or
 * desktop home screen. Linked from the nav, the install banner, and the
 * drawer so people can find it later.
 *
 * <p>The one-tap install prompt only exists in Chromium browsers, so this page
 * is the documented fallback everywhere else. {@code refreshInstallUi} hides
 * the button when the current browser cannot prompt and tags the matching
 * platform card.
 */
@PermitAll
@PageTitle("Install app")
@Route(value = "install", layout = MainLayout.class)
public class InstallView extends VerticalLayout {

    public static final String IOS_PLATFORM = "ios";
    public static final String ANDROID_PLATFORM = "android";
    public static final String DESKTOP_PLATFORM = "desktop";

    public InstallView() {
        setPadding(false);
        setSpacing(false);
        addClassName("page");
        addClassName("install-page");

        add(head());
        add(installNow());
        add(platform(IOS_PLATFORM, "iPhone and iPad", "Safari",
                "Open Unstoppable in Safari. On iOS only Safari can add a site to "
                        + "the home screen; Chrome and Firefox cannot.",
                "Tap the Share button.",
                "Scroll down and choose Add to Home Screen.",
                "Keep Open as Web App turned on. It is on by default; with it off "
                        + "the icon just bookmarks the page and opens inside Safari "
                        + "with the browser bars.",
                "Tap Add. Unstoppable appears on your home screen like an app.")
                .withNote("iOS 16 and earlier have no Open as Web App switch; the "
                        + "home screen icon always opens as a web app there."));
        add(platform(ANDROID_PLATFORM, "Android", "Chrome, Edge, Samsung Internet",
                "Open Unstoppable in Chrome or another Chromium browser.",
                "Tap Install when the browser offers it, or open the browser menu "
                        + "(three dots).",
                "Choose Install app or Add to Home screen.",
                "Confirm the name and tap Install or Add."));
        add(platform(DESKTOP_PLATFORM, "Desktop", "Chrome or Edge",
                "Look for the install icon in the address bar.",
                "Or open the browser menu and choose Install Unstoppable.",
                "Confirm to open the sheet in its own window.")
                .withNote("Firefox and Safari on desktop do not support installing "
                        + "web apps; there the sheet stays a normal browser tab."));
        add(offlineNotes());

        addAttachListener(event -> event.getUI().getPage().executeJs(
                "window.Unstoppable.refreshInstallUi()"));
    }

    private static Div head() {
        Div head = new Div();
        head.addClassName("page-head");
        Div copy = new Div();
        copy.addClassName("page-head-copy");
        Span eyebrow = new Span("Home screen");
        eyebrow.addClassName("eyebrow");
        copy.add(eyebrow);
        copy.add(new H1("Install the app"));
        copy.add(new Paragraph("Keep Unstoppable one tap away. Installed, it opens "
                + "without browser chrome and can record session changes while "
                + "you are offline."));
        head.add(copy);

        RouterLink campaigns = new RouterLink("Back to campaigns", CampaignListView.class);
        Css.add(campaigns, "btn", "btn-ghost");
        head.add(campaigns);
        return head;
    }

    private static Div installNow() {
        Div card = new Div();
        card.addClassName("install-card");
        card.addClassName("install-card-action");

        Div copy = new Div();
        copy.addClassName("install-card-copy");
        copy.add(new H2("Install on this device"));
        copy.add(new Paragraph("The one-tap install button needs a Chromium "
                + "browser: Chrome, Edge or Samsung Internet. Safari and Firefox "
                + "do not offer it, so use the steps for your device below."));

        Paragraph supportNote = new Paragraph("Checking whether this browser can "
                + "install Unstoppable in one tap...");
        supportNote.setId("install-support-note");
        supportNote.addClassName("install-support");

        NativeButton install = new NativeButton("Install now");
        install.getElement().setAttribute("data-install-prompt", "true");
        Css.add(install, "btn", "btn-primary");
        install.addClickListener(event -> {
            UI ui = UI.getCurrent();
            if (ui != null) {
                ui.getPage().executeJs(
                        "window.Unstoppable.promptInstall().then(function (outcome) {"
                                + " if (outcome === 'unavailable') {"
                                + "   var note = document.getElementById('install-fallback');"
                                + "   if (note) { note.hidden = false; }"
                                + " }"
                                + "});");
            }
        });

        Paragraph fallback = new Paragraph("Your browser did not offer an install "
                + "prompt. Follow the steps below for your device.");
        fallback.setId("install-fallback");
        fallback.addClassName("install-fallback");
        fallback.setVisible(false);

        card.add(copy, supportNote, install, fallback);
        return card;
    }

    private static PlatformCard platform(String key, String title, String browser, String... steps) {
        return new PlatformCard(key, title, browser, steps);
    }

    private static Div offlineNotes() {
        Div card = new Div();
        card.addClassName("install-card");
        card.add(new H2("What works offline"));
        OrderedList list = new OrderedList();
        list.add(new ListItem("Record floor boss and quest XP plus notes."));
        list.add(new ListItem("Add session attempts as wins or losses."));
        list.add(new ListItem("Add achievements with XP and a completion date."));
        card.add(list);
        card.add(new Paragraph("Changes save on the device and sync automatically "
                + "when the connection returns. The rest of the sheet stays "
                + "read-only until you are back online."));
        return card;
    }

    private static final class PlatformCard extends Div {

        private PlatformCard(String key, String title, String browser, String... steps) {
            addClassName("install-card");
            getElement().setAttribute("data-install-platform", key);

            Div top = new Div();
            top.addClassName("install-card-top");
            top.add(new H2(title));

            Span device = new Span("Your device");
            device.addClassName("install-this-device");
            top.add(device);

            Span label = new Span(browser);
            label.addClassName("install-browser");
            add(top, label);

            OrderedList list = new OrderedList();
            for (String step : steps) {
                list.add(new ListItem(step));
            }
            add(list);
        }

        private PlatformCard withNote(String note) {
            Paragraph paragraph = new Paragraph(note);
            paragraph.addClassName("install-note");
            add(paragraph);
            return this;
        }
    }
}
