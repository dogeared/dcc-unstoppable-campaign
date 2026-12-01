import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

// Loading the script registers window.Unstoppable, exactly as the browser does.
await import("../../main/frontend/scripts/unstoppable.js");

describe("Unstoppable dropdown keyboard handling", () => {
  function makeCombo(allowCustomValue, options) {
    const opts = options || {};
    const combo = document.createElement("vaadin-combo-box");
    const input = document.createElement("input");
    combo.appendChild(input);
    if (opts.withInput !== false) {
      combo.inputElement = input;
    }
    combo.opened = false;
    combo.allowCustomValue = allowCustomValue;
    combo.__blurInputKeepOpened = vi.fn();
    document.body.appendChild(combo);
    window.Unstoppable.enhanceDropdowns();
    return { combo, input };
  }

  function open(combo) {
    combo.opened = true;
    combo.dispatchEvent(
      new CustomEvent("opened-changed", { detail: { value: true } })
    );
  }

  function tap(target) {
    target.dispatchEvent(
      new Event("pointerdown", { bubbles: true, composed: true })
    );
  }

  beforeEach(() => {
    document.body.innerHTML = "";
    vi.restoreAllMocks();
  });

  afterEach(() => {
    vi.restoreAllMocks();
    vi.unstubAllGlobals();
  });

  it("keeps the keyboard closed on the first tap", () => {
    const { combo, input } = makeCombo(true);

    tap(input);
    open(combo);

    expect(combo.getAttribute("inputmode")).toBe("none");
    expect(input.getAttribute("inputmode")).toBe("none");
    expect(combo.__blurInputKeepOpened).not.toHaveBeenCalled();
  });

  it("shows the keyboard when a freeform combo is tapped again", () => {
    const { combo, input } = makeCombo(true);

    tap(input);
    open(combo);
    tap(input);

    expect(combo.getAttribute("inputmode")).toBe("text");
    expect(input.getAttribute("inputmode")).toBe("text");
    expect(combo.__blurInputKeepOpened).toHaveBeenCalled();
  });

  it("never shows the keyboard for a select-only combo", () => {
    const { combo, input } = makeCombo(false);

    tap(input);
    open(combo);
    tap(input);

    expect(combo.getAttribute("inputmode")).toBe("none");
    expect(input.getAttribute("inputmode")).toBe("none");
    expect(combo.__blurInputKeepOpened).not.toHaveBeenCalled();
  });

  it("resets to list-only mode each time the dropdown opens", () => {
    const { combo, input } = makeCombo(true);

    tap(input);
    open(combo);
    tap(input);
    expect(input.getAttribute("inputmode")).toBe("text");

    open(combo);

    expect(combo.getAttribute("inputmode")).toBe("none");
    expect(input.getAttribute("inputmode")).toBe("none");
  });

  it("does not enable typing when the tap is outside the input", () => {
    const { combo, input } = makeCombo(true);

    open(combo);
    tap(combo);

    expect(input.getAttribute("inputmode")).toBe("none");
    expect(combo.__blurInputKeepOpened).not.toHaveBeenCalled();
  });

  it("handles an upgraded combo without an input element yet", () => {
    const { combo } = makeCombo(true, { withInput: false });

    open(combo);
    tap(combo);

    expect(combo.getAttribute("inputmode")).toBe("none");
  });

  it("enhances combos added after the script loaded", async () => {
    const frames = [];
    vi.stubGlobal("requestAnimationFrame", (callback) => {
      frames.push(callback);
      return frames.length;
    });

    const combo = document.createElement("vaadin-combo-box");
    const input = document.createElement("input");
    combo.appendChild(input);
    combo.inputElement = input;
    combo.allowCustomValue = true;
    document.body.appendChild(combo);

    await new Promise((resolve) => setTimeout(resolve, 0));
    frames.forEach((callback) => callback());

    expect(input.getAttribute("inputmode")).toBe("none");
  });
});

describe("Unstoppable.copyText", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    document.body.innerHTML = "";
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it("uses the async clipboard in a secure context", async () => {
    const writeText = vi.fn().mockResolvedValue(undefined);
    vi.stubGlobal("isSecureContext", true);
    vi.stubGlobal("navigator", { clipboard: { writeText } });

    await window.Unstoppable.copyText("hello");

    expect(writeText).toHaveBeenCalledWith("hello");
    vi.unstubAllGlobals();
  });

  it("falls back to the textarea copy when the clipboard rejects", async () => {
    const writeText = vi.fn().mockRejectedValue(new Error("denied"));
    vi.stubGlobal("isSecureContext", true);
    vi.stubGlobal("navigator", { clipboard: { writeText } });
    const execCommand = vi.fn().mockReturnValue(true);
    document.execCommand = execCommand;

    await window.Unstoppable.copyText("fallback");

    expect(execCommand).toHaveBeenCalledWith("copy");
    expect(document.body.children).toHaveLength(0);
    vi.unstubAllGlobals();
  });

  it("uses the textarea copy outside a secure context", async () => {
    vi.stubGlobal("isSecureContext", false);
    vi.stubGlobal("navigator", {});
    const execCommand = vi.fn().mockReturnValue(true);
    document.execCommand = execCommand;

    await window.Unstoppable.copyText("plain");

    expect(execCommand).toHaveBeenCalledWith("copy");
    vi.unstubAllGlobals();
  });

  it("returns false from the legacy path when execCommand throws", async () => {
    vi.stubGlobal("isSecureContext", false);
    vi.stubGlobal("navigator", {});
    document.execCommand = vi.fn(() => {
      throw new Error("unsupported");
    });

    await window.Unstoppable.copyText("broken");

    expect(document.body.children).toHaveLength(0);
    vi.unstubAllGlobals();
  });
});
