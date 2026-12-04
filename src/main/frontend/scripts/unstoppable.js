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
    return show;
  };

  window.addEventListener("beforeinstallprompt", function (event) {
    event.preventDefault();
    deferredInstallPrompt = event;
    if (typeof window.dispatchEvent === "function") {
      window.dispatchEvent(new CustomEvent("unstoppable-installable"));
    }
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
