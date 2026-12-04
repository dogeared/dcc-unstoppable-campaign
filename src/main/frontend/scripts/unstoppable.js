/*
 * Browser-side helpers for the Unstoppable campaign sheet.
 * Java views call these through window.Unstoppable so no inline script
 * strings live in the UI code.
 *
 * Do not force inputmode="none" on any input here. Suppressing the input mode
 * on touch leaves the user unable to type, and Vaadin already manages the
 * keyboard for dropdowns and text fields. The achievement name is a plain
 * text field; it is not a dropdown.
 */
window.Unstoppable = window.Unstoppable || {};

(function () {
  "use strict";

  var OFFLINE_KEY = "unstoppable.offline.v1";
  var INSTALL_DISMISSED_KEY = "unstoppable.install.dismissed";
  var deferredInstallPrompt = null;

  function emptyOfflineState() {
    return {
      ownerSubject: null,
      lastCampaignId: null,
      sheets: {},
      queue: []
    };
  }

  function readOfflineState() {
    try {
      var raw = window.localStorage.getItem(OFFLINE_KEY);
      if (!raw) {
        return emptyOfflineState();
      }
      var parsed = JSON.parse(raw);
      return parsed && typeof parsed === "object"
        ? parsed
        : emptyOfflineState();
    } catch (error) {
      return emptyOfflineState();
    }
  }

  function writeOfflineState(state) {
    try {
      window.localStorage.setItem(OFFLINE_KEY, JSON.stringify(state));
      return true;
    } catch (error) {
      return false;
    }
  }

  window.Unstoppable.readOfflineState = readOfflineState;
  window.Unstoppable.writeOfflineState = writeOfflineState;

  /*
   * Fetches the offline sheet for a campaign the user just opened and keeps it
   * in localStorage. The offline page reads the same key, so no extra network
   * request is needed when the connection drops.
   */
  window.Unstoppable.rememberSheet = function (campaignId, subject) {
    if (!navigator.onLine || typeof fetch !== "function") {
      return Promise.resolve(false);
    }
    return fetch("/api/offline/sheet/" + encodeURIComponent(campaignId), {
      credentials: "same-origin",
      headers: { Accept: "application/json" }
    })
      .then(function (response) {
        if (!response.ok) {
          throw new Error("Could not cache the campaign");
        }
        return response.json();
      })
      .then(function (sheet) {
        var state = readOfflineState();
        if (state.ownerSubject && subject && state.ownerSubject !== subject) {
          state = emptyOfflineState();
        }
        state.ownerSubject = subject || null;
        state.sheets[sheet.id] = {
          sheet: sheet,
          cachedAt: Date.now()
        };
        state.lastCampaignId = sheet.id;
        var stored = writeOfflineState(state);
        if (stored && typeof window.dispatchEvent === "function") {
          window.dispatchEvent(new CustomEvent("unstoppable-offline-cache", {
            detail: { campaignId: sheet.id }
          }));
        }
        return stored;
      })
      .catch(function () {
        return false;
      });
  };

  window.Unstoppable.isStandalone = function () {
    return (window.matchMedia &&
        window.matchMedia("(display-mode: standalone)").matches) ||
      window.navigator.standalone === true;
  };

  window.Unstoppable.installDismissed = function () {
    try {
      return window.localStorage.getItem(INSTALL_DISMISSED_KEY) === "1";
    } catch (error) {
      return false;
    }
  };

  window.Unstoppable.dismissInstall = function () {
    try {
      window.localStorage.setItem(INSTALL_DISMISSED_KEY, "1");
    } catch (error) {
      // Ignore storage failures; the banner just reappears next time.
    }
  };

  window.Unstoppable.canPromptInstall = function () {
    return deferredInstallPrompt !== null;
  };

  /*
   * Returns "accepted", "dismissed" or "unavailable". The caller opens the
   * platform instructions when the browser has no install prompt.
   */
  window.Unstoppable.promptInstall = function () {
    if (!deferredInstallPrompt) {
      return Promise.resolve("unavailable");
    }
    var prompt = deferredInstallPrompt;
    deferredInstallPrompt = null;
    prompt.prompt();
    return prompt.userChoice
      .then(function (choice) {
        return choice && choice.outcome ? choice.outcome : "dismissed";
      })
      .catch(function () {
        return "dismissed";
      });
  };

  window.Unstoppable.installPlatform = function () {
    var ua = window.navigator.userAgent || "";
    if (/iPad|iPhone|iPod/.test(ua) ||
        (ua.indexOf("Macintosh") >= 0 && window.navigator.maxTouchPoints > 1)) {
      return "ios";
    }
    if (/Android/i.test(ua)) {
      return "android";
    }
    return "desktop";
  };

  /*
   * Only Chromium browsers (Chrome, Edge, Samsung Internet) fire
   * beforeinstallprompt, so only they can offer the one-tap install button.
   * Safari and Firefox never do: on iPhone and iPad the Share > Add to Home
   * Screen route is the only way to install, and it has to be done by hand.
   * The prompt is also the only reliable installability signal we get, so
   * "no prompt" means "show the manual steps".
   */
  window.Unstoppable.installSupport = function () {
    var canPrompt = window.Unstoppable.canPromptInstall();
    return {
      platform: window.Unstoppable.installPlatform(),
      canPrompt: canPrompt,
      manualOnly: !canPrompt
    };
  };

  window.Unstoppable.installSupportNote = function (support) {
    if (support.canPrompt) {
      return "This browser can install Unstoppable in one tap.";
    }
    if (support.platform === "ios") {
      return "Safari on iPhone and iPad has no install button. Add Unstoppable "
        + "to the home screen from the Share menu, and keep Open as Web App on.";
    }
    return "This browser has no one-tap install. Add Unstoppable to your home "
      + "screen from the browser menu.";
  };

  /*
   * Points the install UI at the current browser: hides the one-tap button
   * when the browser cannot prompt, explains why, and tags the card for this
   * device. Safe to call repeatedly. The optional support argument exists for
   * tests; callers normally pass nothing.
   */
  window.Unstoppable.refreshInstallUi = function (support) {
    support = support || window.Unstoppable.installSupport();
    var standalone = window.Unstoppable.isStandalone();

    var banner = document.getElementById("install-banner");
    if (banner) {
      banner.classList.toggle("can-prompt-install", support.canPrompt && !standalone);
    }

    var buttons = document.querySelectorAll("[data-install-prompt]");
    for (var i = 0; i < buttons.length; i += 1) {
      buttons[i].hidden = !support.canPrompt;
    }

    var note = document.getElementById("install-support-note");
    if (note) {
      note.textContent = window.Unstoppable.installSupportNote(support);
      note.classList.toggle("install-support-manual", support.manualOnly);
    }

    var cards = document.querySelectorAll("[data-install-platform]");
    for (var j = 0; j < cards.length; j += 1) {
      cards[j].classList.toggle("is-this-device",
        cards[j].getAttribute("data-install-platform") === support.platform);
    }

    return support;
  };

  /*
   * Shows the install banner only when the app is not already installed and
   * the person has not dismissed it. Called from Java after the banner mounts.
   */
  window.Unstoppable.mountInstallBanner = function (id) {
    var banner = document.getElementById(id);
    if (!banner) {
      return false;
    }
    var show = !window.Unstoppable.isStandalone() &&
      !window.Unstoppable.installDismissed();
    banner.classList.toggle("is-visible", show);
    window.Unstoppable.refreshInstallUi();
    return show;
  };

  window.addEventListener("beforeinstallprompt", function (event) {
    event.preventDefault();
    deferredInstallPrompt = event;
    window.Unstoppable.refreshInstallUi();
    if (typeof window.dispatchEvent === "function") {
      window.dispatchEvent(new CustomEvent("unstoppable-installable"));
    }
  });

  window.addEventListener("appinstalled", function () {
    var banner = document.getElementById("install-banner");
    if (banner) {
      banner.classList.remove("is-visible");
      banner.classList.remove("can-prompt-install");
    }
    window.Unstoppable.refreshInstallUi();
  });

  function legacyCopy(text) {
    var area = document.createElement("textarea");
    area.value = text;
    area.setAttribute("readonly", "");
    area.className = "u-clipboard-proxy";
    document.body.appendChild(area);
    area.select();
    var copied = false;
    try {
      copied = document.execCommand("copy");
    } catch (error) {
      copied = false;
    }
    document.body.removeChild(area);
    return copied;
  }

  window.Unstoppable.copyText = function (text) {
    if (navigator.clipboard && window.isSecureContext) {
      return navigator.clipboard.writeText(text).catch(function () {
        legacyCopy(text);
      });
    }
    legacyCopy(text);
    return Promise.resolve();
  };
})();
