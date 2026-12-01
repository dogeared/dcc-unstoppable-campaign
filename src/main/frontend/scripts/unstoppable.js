/*
 * Browser-side helpers for the Unstoppable campaign sheet.
 * Java views call these through window.Unstoppable so no inline script
 * strings live in the UI code.
 */
window.Unstoppable = window.Unstoppable || {};

(function () {
  "use strict";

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

  /*
   * Dropdowns on touch devices.
   *
   * Vaadin's ComboBox focuses a real text input, so the first tap opens the
   * virtual keyboard even when the user only wants to pick an item. Select
   * components have no text input, so they never show a keyboard. For the
   * remaining freeform ComboBox, keep the input in "none" input mode until the
   * list is already open and the user taps the input a second time; only then
   * switch to text mode so typing is still possible.
   */
  var keyboardLazy = new WeakSet();
  var comboSelector = "vaadin-combo-box";

  function setInputMode(combo, mode) {
    combo.setAttribute("inputmode", mode);
    var input = combo.inputElement;
    if (input) {
      input.setAttribute("inputmode", mode);
    }
  }

  function setupDropdownKeyboard(combo) {
    if (keyboardLazy.has(combo)) {
      return;
    }
    keyboardLazy.add(combo);
    setInputMode(combo, "none");

    combo.addEventListener("opened-changed", function () {
      // Every open starts in list-only mode, including after a custom value.
      setInputMode(combo, "none");
    });

    combo.addEventListener(
      "pointerdown",
      function (event) {
        var input = combo.inputElement;
        if (!combo.opened || !combo.allowCustomValue || !input) {
          return;
        }
        if (event.composedPath().indexOf(input) === -1) {
          return;
        }
        setInputMode(combo, "text");
        // Re-focus so the OS treats this second tap as a typing gesture.
        combo.__blurInputKeepOpened();
        input.focus();
      },
      true
    );
  }

  function enhanceDropdowns() {
    var combos = document.querySelectorAll(comboSelector);
    Array.prototype.forEach.call(combos, setupDropdownKeyboard);
  }

  window.Unstoppable.enhanceDropdowns = enhanceDropdowns;

  enhanceDropdowns();

  new MutationObserver(function () {
    window.requestAnimationFrame(enhanceDropdowns);
  }).observe(document.documentElement, { childList: true, subtree: true });

  customElements.whenDefined(comboSelector).then(enhanceDropdowns);
})();
