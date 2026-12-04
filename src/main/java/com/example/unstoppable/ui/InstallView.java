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
 */
@PermitAll
@PageTitle("Install app")
@Route(value = "install", layout = MainLayout.class)
public class InstallView extends VerticalLayout {

    public InstallView() {
        setPadding(false);
        setSpacing(false);
        addClassName("page");
        addClassName("install-page");

        add(head());
        add(installNow());
        add(platform("iPhone and iPad", "Safari",
                "Tap the Share button.",
                "Scroll down and choose Add to Home Screen.",
                "Tap Add. Unstoppable appears on your home screen like an app."));
        add(platform("Android", "Chrome",
                "Open the browser menu (three dots).",
                "Choose Install app or Add to Home screen.",
                "Confirm the name and tap Install or Add."));
        add(platform("Desktop", "Chrome or Edge",
                "Look for the install icon in the address bar.",
                "Or open the browser menu and choose Install Unstoppable.",
                "Confirm to open the sheet in its own window."));
        add(offlineNotes());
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
        copy.add(new Paragraph("If your browser supports one-tap install, use the "
                + "button. Otherwise follow the steps for your device below."));

        NativeButton install = new NativeButton("Install now");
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

        card.add(copy, install, fallback);
        return card;
    }

    private static Div platform(String title, String browser, String... steps) {
        Div card = new Div();
        card.addClassName("install-card");
        H2 heading = new H2(title);
        Span label = new Span(browser);
        label.addClassName("install-browser");
        card.add(heading, label);

        OrderedList list = new OrderedList();
        for (String step : steps) {
            list.add(new ListItem(step));
        }
        card.add(list);
        return card;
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
}
