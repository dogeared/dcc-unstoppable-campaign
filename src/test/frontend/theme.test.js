import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

/*
 * theme.js applies the theme as soon as it loads, so the media query and
 * storage state must be set up before the import. The module binds its
 * document listeners once, which lets the suite re-read preferences through
 * the public Theme API instead of reloading the script.
 */
const media = {
  matches: true,
  listeners: [],
  addEventListener: vi.fn((event, handler) => {
    if (event === "change") {
      media.listeners.push(handler);
    }
  }),
  removeEventListener: vi.fn()
};

window.matchMedia = vi.fn(() => media);
window.localStorage.clear();

await import("../../main/resources/META-INF/resources/scripts/theme.js");

const Theme = window.Unstoppable.Theme;

function themeColor() {
  return document.querySelector('meta[name="theme-color"]').getAttribute("content");
}

describe("Unstoppable.Theme", () => {
  beforeEach(() => {
    window.localStorage.clear();
    document.documentElement.removeAttribute("data-theme");
    document.documentElement.style.colorScheme = "";
    document.head.innerHTML = '<meta name="theme-color" content="#000000">';
    document.body.innerHTML = "";
    media.matches = true;
    Theme.refresh();
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it("follows the system preference when nothing is stored", () => {
    expect(Theme.get()).toBe("light");
    expect(document.documentElement.getAttribute("data-theme")).toBe("light");
    expect(document.documentElement.style.colorScheme).toBe("light");
    expect(themeColor()).toBe("#e6dfd0");
  });

  it("applies and remembers an explicit choice over the system theme", () => {
    Theme.set("dark");

    expect(Theme.get()).toBe("dark");
    expect(document.documentElement.getAttribute("data-theme")).toBe("dark");
    expect(document.documentElement.style.colorScheme).toBe("dark");
    expect(window.localStorage.getItem("unstoppable.theme")).toBe("dark");
    expect(themeColor()).toBe("#080b0e");
  });

  it("coerces unknown choices to dark", () => {
    Theme.set("sepia");

    expect(Theme.get()).toBe("dark");
    expect(window.localStorage.getItem("unstoppable.theme")).toBe("dark");
  });

  it("refreshes from the stored choice, then the system when it is cleared", () => {
    Theme.set("dark");
    Theme.refresh();
    expect(Theme.get()).toBe("dark");

    window.localStorage.removeItem("unstoppable.theme");
    media.matches = true;
    Theme.refresh();
    expect(Theme.get()).toBe("light");
  });

  it("ignores system changes once the visitor has chosen", () => {
    Theme.set("dark");
    media.matches = true;

    media.listeners.forEach((listener) => listener({ matches: true }));

    expect(Theme.get()).toBe("dark");
  });

  it("follows system changes while the visitor has no stored choice", () => {
    window.localStorage.removeItem("unstoppable.theme");
    media.matches = false;

    media.listeners.forEach((listener) => listener({ matches: false }));

    expect(Theme.get()).toBe("dark");
    expect(themeColor()).toBe("#080b0e");
  });

  it("re-reads the theme when another tab changes the stored value", () => {
    window.localStorage.setItem("unstoppable.theme", "light");

    window.dispatchEvent(
      new StorageEvent("storage", { key: "unstoppable.theme" })
    );

    expect(Theme.get()).toBe("light");
  });

  it("toggles on a click and updates the accessible label", () => {
    const toggle = document.createElement("button");
    toggle.setAttribute("data-theme-toggle", "");
    document.body.append(toggle);

    Theme.set("light");
    expect(toggle.getAttribute("aria-label")).toBe("Switch to dark mode");

    toggle.click();

    expect(Theme.get()).toBe("dark");
    expect(window.localStorage.getItem("unstoppable.theme")).toBe("dark");
    expect(toggle.getAttribute("aria-label")).toBe("Switch to light mode");
    expect(toggle.getAttribute("title")).toBe("Switch to light mode");
  });

  it("toggles when the click lands on an icon inside the button", () => {
    const toggle = document.createElement("button");
    toggle.setAttribute("data-theme-toggle", "");
    const icon = document.createElement("span");
    toggle.append(icon);
    document.body.append(toggle);

    Theme.set("dark");
    icon.click();

    expect(Theme.get()).toBe("light");
  });

  it("still applies a theme when storage is unavailable", () => {
    vi.spyOn(Storage.prototype, "getItem").mockImplementation(() => {
      throw new Error("blocked");
    });
    vi.spyOn(Storage.prototype, "setItem").mockImplementation(() => {
      throw new Error("blocked");
    });
    media.matches = true;

    expect(() => Theme.set("dark")).not.toThrow();
    expect(Theme.get()).toBe("dark");
    expect(() => Theme.refresh()).not.toThrow();
    expect(Theme.get()).toBe("light");
  });

  it("works without a theme-color meta tag", () => {
    document.head.innerHTML = "";
    media.matches = false;

    expect(() => Theme.refresh()).not.toThrow();
    expect(Theme.get()).toBe("dark");
  });
});
