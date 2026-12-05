/*
 * Theme bootstrap for the Unstoppable campaign sheet.
 *
 * This file runs before first paint, both inline in the Vaadin document head
 * and as a plain script on the cached offline page. It sets data-theme on the
 * root element so the light token overrides apply without a flash of the wrong
 * theme, remembers an explicit choice, and falls back to the system preference
 * when the visitor has not chosen yet.
 *
 * Do not import this from a module or wrap it in an event listener: the whole
 * point is that it applies the theme synchronously while the head is parsed.
 */
(function () {
  "use strict";

  var STORAGE_KEY = "unstoppable.theme";
  var DARK_COLOR = "#080b0e";
  var LIGHT_COLOR = "#e6dfd0";

  var root = document.documentElement;
  var media = window.matchMedia
    ? window.matchMedia("(prefers-color-scheme: light)")
    : null;

  function storedTheme() {
    try {
      var value = window.localStorage.getItem(STORAGE_KEY);
      return value === "light" || value === "dark" ? value : null;
    } catch (error) {
      // Private browsing or disabled storage: fall back to the system theme.
      return null;
    }
  }

  function systemTheme() {
    return media && media.matches ? "light" : "dark";
  }

  function preferredTheme() {
    return storedTheme() || systemTheme();
  }

  function rememberTheme(theme) {
    try {
      window.localStorage.setItem(STORAGE_KEY, theme);
    } catch (error) {
      // The theme still applies for this page even if it cannot be stored.
    }
  }

  function labelFor(theme) {
    return theme === "light" ? "Switch to dark mode" : "Switch to light mode";
  }

  function updateToggles(theme) {
    var toggles = document.querySelectorAll("[data-theme-toggle]");
    for (var i = 0; i < toggles.length; i++) {
      toggles[i].setAttribute("aria-label", labelFor(theme));
      toggles[i].setAttribute("title", labelFor(theme));
    }
  }

  function applyTheme(theme) {
    var choice = theme === "light" ? "light" : "dark";
    root.setAttribute("data-theme", choice);
    root.style.colorScheme = choice;

    var meta = document.querySelector('meta[name="theme-color"]');
    if (meta) {
      meta.setAttribute("content", choice === "light" ? LIGHT_COLOR : DARK_COLOR);
    }

    updateToggles(choice);
    return choice;
  }

  function setTheme(theme, persist) {
    var choice = applyTheme(theme);
    if (persist) {
      rememberTheme(choice);
    }
    return choice;
  }

  function toggleTheme() {
    return setTheme(currentTheme() === "light" ? "dark" : "light", true);
  }

  function currentTheme() {
    return root.getAttribute("data-theme") === "light" ? "light" : "dark";
  }

  // Apply immediately, before the stylesheet has painted anything.
  applyTheme(preferredTheme());

  // Vaadin appends its PWA meta tags and the server-rendered header after the
  // head finishes parsing, so re-run once the document is ready to update the
  // theme-color meta and the toggle labels.
  var syncDocument = function () {
    applyTheme(currentTheme());
  };
  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", syncDocument);
  } else {
    syncDocument();
  }

  window.Unstoppable = window.Unstoppable || {};
  window.Unstoppable.Theme = {
    storageKey: STORAGE_KEY,
    get: currentTheme,
    set: function (theme) {
      return setTheme(theme, true);
    },
    toggle: toggleTheme,
    // Re-read the stored or system preference. Used when storage is cleared
    // from another tab or when a test needs to re-run the bootstrap.
    refresh: function () {
      return applyTheme(preferredTheme());
    }
  };

  // Toggles live in server-rendered markup without a Vaadin server listener, so
  // the click is handled here and the theme changes without a round trip.
  document.addEventListener("click", function (event) {
    var target = event.target;
    if (!target || !target.closest) {
      return;
    }
    var toggle = target.closest("[data-theme-toggle]");
    if (!toggle) {
      return;
    }
    event.preventDefault();
    toggleTheme();
  });

  if (media) {
    var onSystemChange = function () {
      if (!storedTheme()) {
        applyTheme(systemTheme());
      }
    };
    if (media.addEventListener) {
      media.addEventListener("change", onSystemChange);
    } else if (media.addListener) {
      media.addListener(onSystemChange);
    }
  }

  window.addEventListener("storage", function (event) {
    if (event.key === STORAGE_KEY) {
      applyTheme(preferredTheme());
    }
  });
})();
