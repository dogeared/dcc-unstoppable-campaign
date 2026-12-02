/*
 * Browser-side helpers for the Unstoppable campaign sheet.
 * Java views call these through window.Unstoppable so no inline script
 * strings live in the UI code.
 *
 * Do not force inputmode="none" on ComboBoxes here. The achievement field is
 * both a picker and a freeform text field, and suppressing the input mode on
 * touch leaves the user unable to type. Vaadin already keeps the keyboard
 * closed when a dropdown is opened by tapping the toggle or by scrolling, and
 * shows it when the text input itself is focused.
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
})();
