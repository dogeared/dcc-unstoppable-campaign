import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

// Loading the script registers window.Unstoppable, exactly as the browser does.
await import("../../main/frontend/scripts/unstoppable.js");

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

describe("offline cache", () => {
  beforeEach(() => {
    window.localStorage.clear();
    vi.restoreAllMocks();
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    window.localStorage.clear();
    vi.restoreAllMocks();
  });

  it("fetches and caches the sheet for the current subject", async () => {
    const sheet = { id: "campaign-1", partyName: "The Brave", floors: [] };
    const fetchMock = vi.fn().mockResolvedValue({
      ok: true,
      json: () => Promise.resolve(sheet)
    });
    vi.stubGlobal("fetch", fetchMock);

    const stored = await window.Unstoppable.rememberSheet("campaign-1", "owner");

    expect(stored).toBe(true);
    expect(fetchMock).toHaveBeenCalledWith("/api/offline/sheet/campaign-1", {
      credentials: "same-origin",
      headers: { Accept: "application/json" }
    });
    const state = window.Unstoppable.readOfflineState();
    expect(state.ownerSubject).toBe("owner");
    expect(state.lastCampaignId).toBe("campaign-1");
    expect(state.sheets["campaign-1"].sheet).toEqual(sheet);
  });

  it("clears another user's cached data instead of mixing it", async () => {
    window.Unstoppable.writeOfflineState({
      ownerSubject: "someone-else",
      lastCampaignId: "old",
      sheets: { old: { sheet: { id: "old" } } },
      queue: [{ id: "queued" }]
    });
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue({
      ok: true,
      json: () => Promise.resolve({ id: "campaign-2" })
    }));

    await window.Unstoppable.rememberSheet("campaign-2", "owner");

    const state = window.Unstoppable.readOfflineState();
    expect(state.ownerSubject).toBe("owner");
    expect(state.sheets.old).toBeUndefined();
    expect(state.queue).toEqual([]);
    expect(state.lastCampaignId).toBe("campaign-2");
  });

  it("does not fetch while offline", async () => {
    vi.stubGlobal("navigator", { onLine: false });
    vi.stubGlobal("fetch", vi.fn());

    await expect(window.Unstoppable.rememberSheet("campaign-1", "owner"))
      .resolves.toBe(false);
    expect(window.localStorage.getItem("unstoppable.offline.v1")).toBeNull();
    vi.unstubAllGlobals();
  });

  it("returns false when the cache request fails", async () => {
    vi.stubGlobal("navigator", { onLine: true });
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue({ ok: false }));

    await expect(window.Unstoppable.rememberSheet("campaign-1", "owner"))
      .resolves.toBe(false);
    vi.unstubAllGlobals();
  });

  it("falls back to an empty state for malformed storage", () => {
    window.localStorage.setItem("unstoppable.offline.v1", "not-json");
    expect(window.Unstoppable.readOfflineState()).toEqual({
      ownerSubject: null,
      lastCampaignId: null,
      sheets: {},
      queue: []
    });
  });

  it("reports a failed write instead of throwing", () => {
    vi.stubGlobal("localStorage", {
      getItem: () => null,
      setItem: () => {
        throw new Error("quota");
      }
    });
    expect(window.Unstoppable.writeOfflineState({ queue: [] })).toBe(false);
  });
});

describe("install helpers", () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    window.localStorage.clear();
    vi.restoreAllMocks();
  });

  it("detects standalone mode", () => {
    vi.stubGlobal("matchMedia", () => ({ matches: true }));
    vi.stubGlobal("navigator", {});
    expect(window.Unstoppable.isStandalone()).toBe(true);

    vi.stubGlobal("matchMedia", () => ({ matches: false }));
    vi.stubGlobal("navigator", { standalone: true });
    expect(window.Unstoppable.isStandalone()).toBe(true);
  });

  it("remembers a dismissed banner", () => {
    expect(window.Unstoppable.installDismissed()).toBe(false);
    window.Unstoppable.dismissInstall();
    expect(window.Unstoppable.installDismissed()).toBe(true);
  });

  it("reports unavailable when the browser has no install prompt", async () => {
    expect(window.Unstoppable.canPromptInstall()).toBe(false);
    await expect(window.Unstoppable.promptInstall()).resolves.toBe("unavailable");
  });

  it("uses the captured install prompt once", async () => {
    const prompt = vi.fn();
    const event = new Event("beforeinstallprompt");
    event.prompt = prompt;
    event.userChoice = Promise.resolve({ outcome: "accepted" });
    window.dispatchEvent(event);

    expect(window.Unstoppable.canPromptInstall()).toBe(true);
    await expect(window.Unstoppable.promptInstall()).resolves.toBe("accepted");
    expect(prompt).toHaveBeenCalledTimes(1);
    expect(window.Unstoppable.canPromptInstall()).toBe(false);
  });

  it("shows the install banner only when it should", () => {
    expect(window.Unstoppable.mountInstallBanner("missing")).toBe(false);

    const banner = document.createElement("div");
    banner.id = "install-banner";
    document.body.appendChild(banner);

    expect(window.Unstoppable.mountInstallBanner("install-banner")).toBe(true);
    expect(banner.classList.contains("is-visible")).toBe(true);

    window.Unstoppable.dismissInstall();
    expect(window.Unstoppable.mountInstallBanner("install-banner")).toBe(false);
    expect(banner.classList.contains("is-visible")).toBe(false);

    window.localStorage.clear();
    vi.stubGlobal("matchMedia", () => ({ matches: true }));
    expect(window.Unstoppable.mountInstallBanner("install-banner")).toBe(false);

    document.body.innerHTML = "";
  });

  it("tolerates storage that throws", () => {
    vi.stubGlobal("localStorage", {
      getItem: () => {
        throw new Error("blocked");
      },
      setItem: () => {
        throw new Error("blocked");
      }
    });
    expect(window.Unstoppable.installDismissed()).toBe(false);
    expect(() => window.Unstoppable.dismissInstall()).not.toThrow();
    vi.unstubAllGlobals();
  });

  it("treats a dismissed install prompt as dismissed", async () => {
    const prompt = vi.fn();
    const event = new Event("beforeinstallprompt");
    event.prompt = prompt;
    event.userChoice = Promise.resolve(null);
    window.dispatchEvent(event);

    await expect(window.Unstoppable.promptInstall()).resolves.toBe("dismissed");
  });

  it("treats an install prompt failure as dismissed", async () => {
    const prompt = vi.fn();
    const event = new Event("beforeinstallprompt");
    event.prompt = prompt;
    event.userChoice = Promise.reject(new Error("not allowed"));
    window.dispatchEvent(event);

    await expect(window.Unstoppable.promptInstall()).resolves.toBe("dismissed");
  });

  it("reports not standalone when the browser exposes no hint", () => {
    vi.stubGlobal("matchMedia", () => ({ matches: false }));
    vi.stubGlobal("navigator", {});
    expect(window.Unstoppable.isStandalone()).toBe(false);
  });

  it("treats an iPad in desktop mode as iOS", () => {
    vi.stubGlobal("navigator", {
      userAgent: "Mozilla/5.0 (Macintosh; Intel Mac OS X 14_0)",
      maxTouchPoints: 2
    });
    expect(window.Unstoppable.installPlatform()).toBe("ios");
  });

  it("detects iOS, Android and desktop", () => {
    vi.stubGlobal("navigator", { userAgent: "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X)" });
    expect(window.Unstoppable.installPlatform()).toBe("ios");

    vi.stubGlobal("navigator", { userAgent: "Mozilla/5.0 (Linux; Android 14)" });
    expect(window.Unstoppable.installPlatform()).toBe("android");

    vi.stubGlobal("navigator", { userAgent: "Mozilla/5.0 (Macintosh; Intel Mac OS X 14_0)", maxTouchPoints: 0 });
    expect(window.Unstoppable.installPlatform()).toBe("desktop");
  });

  it("derives install support from the platform and the captured prompt", () => {
    vi.stubGlobal("navigator", { userAgent: "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X)" });

    const support = window.Unstoppable.installSupport();

    expect(support.platform).toBe("ios");
    expect(support.canPrompt).toBe(window.Unstoppable.canPromptInstall());
    expect(support.manualOnly).toBe(!support.canPrompt);
  });

  it("explains why the one-tap button is missing", () => {
    expect(window.Unstoppable.installSupportNote({ platform: "ios", canPrompt: false }))
      .toContain("Open as Web App");
    expect(window.Unstoppable.installSupportNote({ platform: "android", canPrompt: false }))
      .toContain("browser menu");
    expect(window.Unstoppable.installSupportNote({ platform: "android", canPrompt: true }))
      .toContain("one tap");
  });

  it("hides the one-tap button on a browser that cannot prompt", () => {
    vi.stubGlobal("navigator", { userAgent: "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X)" });
    document.body.innerHTML =
      '<div id="install-banner"></div>' +
      '<button data-install-prompt>Install now</button>' +
      '<p id="install-support-note"></p>' +
      '<div data-install-platform="ios"></div>' +
      '<div data-install-platform="android"></div>';

    window.Unstoppable.refreshInstallUi();

    expect(document.querySelector("[data-install-prompt]").hidden).toBe(true);
    expect(document.getElementById("install-banner").classList.contains("can-prompt-install")).toBe(false);
    expect(document.getElementById("install-support-note").textContent).toContain("Open as Web App");
    expect(document.querySelector('[data-install-platform="ios"]').classList.contains("is-this-device")).toBe(true);
    expect(document.querySelector('[data-install-platform="android"]').classList.contains("is-this-device")).toBe(false);

    document.body.innerHTML = "";
  });

  it("shows the one-tap button on a browser that can prompt", () => {
    vi.stubGlobal("navigator", { userAgent: "Mozilla/5.0 (Linux; Android 14)" });
    document.body.innerHTML =
      '<div id="install-banner"></div>' +
      '<button data-install-prompt>Install now</button>' +
      '<p id="install-support-note"></p>' +
      '<div data-install-platform="android"></div>';

    const support = window.Unstoppable.refreshInstallUi({
      platform: "android",
      canPrompt: true,
      manualOnly: false
    });

    expect(support.platform).toBe("android");
    expect(document.querySelector("[data-install-prompt]").hidden).toBe(false);
    expect(document.getElementById("install-banner").classList.contains("can-prompt-install")).toBe(true);
    expect(document.getElementById("install-support-note").textContent).toContain("one tap");
    expect(document.querySelector('[data-install-platform="android"]').classList.contains("is-this-device")).toBe(true);

    document.body.innerHTML = "";
  });
});
