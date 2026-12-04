package com.example.unstoppable.ui;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.NativeButton;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.RouterLink;

/**
 * A dismissible prompt for adding the app to the home screen. The browser-side
 * helper only reveals it when the app is not already installed and the person
 * has not dismissed it before.
 */
public class InstallBanner extends Div {

    public static final String ID = "install-banner";

    public InstallBanner() {
        setId(ID);
        addClassName("install-banner");

        Div copy = new Div();
        copy.addClassName("install-banner-copy");
        Span title = new Span("Keep the sheet one tap away");
        title.addClassName("install-banner-title");
        Span detail = new Span("Install Unstoppable for quicker access and offline "
                + "session edits.");
        detail.addClassName("install-banner-detail");
        copy.add(title, detail);

        Div actions = new Div();
        actions.addClassName("install-banner-actions");

        NativeButton install = new NativeButton("Install");
        Css.add(install, "btn", "btn-primary", "install-banner-install");
        install.addClickListener(event -> promptInstall());

        RouterLink steps = new RouterLink("How to install", InstallView.class);
        Css.add(steps, "btn", "btn-ghost");

        NativeButton dismiss = new NativeButton("Not now");
        Css.add(dismiss, "btn", "btn-ghost", "install-banner-dismiss");
        dismiss.addClickListener(event -> dismiss());

        actions.add(install, steps, dismiss);
        add(copy, actions);

        addAttachListener(event -> event.getUI().getPage().executeJs(
                "window.Unstoppable.mountInstallBanner($0)", ID));
    }

    private void promptInstall() {
        UI ui = UI.getCurrent();
        if (ui == null) {
            return;
        }
        ui.getPage().executeJs(
                "window.Unstoppable.promptInstall().then(function (outcome) {"
                        + " if (outcome === 'unavailable') {"
                        + "   window.location.href = '/install';"
                        + " } else {"
                        + "   var banner = document.getElementById('" + ID + "');"
                        + "   if (banner) { banner.classList.remove('is-visible'); }"
                        + " }"
                        + "});");
    }

    private void dismiss() {
        UI ui = UI.getCurrent();
        if (ui == null) {
            return;
        }
        ui.getPage().executeJs(
                "window.Unstoppable.dismissInstall();"
                        + "var banner = document.getElementById('" + ID + "');"
                        + "if (banner) { banner.classList.remove('is-visible'); }");
    }
}
