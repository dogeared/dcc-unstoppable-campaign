/*
 * Standalone offline editor for the campaign sheet.
 *
 * Vaadin Flow renders on the server, so it cannot edit anything without a
 * connection. This page is cached by the service worker and talks to the small
 * JSON API at /api/offline. It keeps the last sheet and a queue of edits in
 * localStorage, then replays the queue when the browser comes back online.
 */
(function () {
  "use strict";

  var OFFLINE_KEY = "unstoppable.offline.v1";

  var app = document.getElementById("app");
  var statusBox = document.getElementById("connection-status");
  var statusLabel = document.getElementById("connection-label");
  var toastBox = document.getElementById("toast");

  var syncing = false;
  var toastTimer = null;

  function emptyState() {
    return {
      ownerSubject: null,
      lastCampaignId: null,
      sheets: {},
      queue: []
    };
  }

  function readState() {
    try {
      var raw = window.localStorage.getItem(OFFLINE_KEY);
      if (!raw) {
        return emptyState();
      }
      var parsed = JSON.parse(raw);
      if (!parsed || typeof parsed !== "object") {
        return emptyState();
      }
      return {
        ownerSubject: parsed.ownerSubject || null,
        lastCampaignId: parsed.lastCampaignId || null,
        sheets: parsed.sheets && typeof parsed.sheets === "object" ? parsed.sheets : {},
        queue: Array.isArray(parsed.queue) ? parsed.queue : []
      };
    } catch (error) {
      return emptyState();
    }
  }

  function writeState(state) {
    try {
      window.localStorage.setItem(OFFLINE_KEY, JSON.stringify(state));
      return true;
    } catch (error) {
      toast("This device could not store the change. Free up space and try again.");
      return false;
    }
  }

  function newId() {
    if (window.crypto && typeof window.crypto.randomUUID === "function") {
      return window.crypto.randomUUID();
    }
    return "xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx".replace(/[xy]/g, function (c) {
      var r = Math.floor(Math.random() * 16);
      var v = c === "x" ? r : (r & 0x3) | 0x8;
      return v.toString(16);
    });
  }

  function today() {
    var now = new Date();
    var month = String(now.getMonth() + 1).padStart(2, "0");
    var day = String(now.getDate()).padStart(2, "0");
    return now.getFullYear() + "-" + month + "-" + day;
  }

  function el(tag, className, text) {
    var node = document.createElement(tag);
    if (className) {
      node.className = className;
    }
    if (text !== undefined && text !== null) {
      node.textContent = String(text);
    }
    return node;
  }

  function button(label, className, handler) {
    var node = el("button", className || "offline-button", label);
    node.type = "button";
    node.addEventListener("click", handler);
    return node;
  }

  function toast(message) {
    if (!toastBox) {
      return;
    }
    toastBox.textContent = message;
    toastBox.classList.add("is-visible");
    if (toastTimer) {
      window.clearTimeout(toastTimer);
    }
    toastTimer = window.setTimeout(function () {
      toastBox.classList.remove("is-visible");
    }, 5000);
  }

  function updateConnection() {
    var online = navigator.onLine;
    if (statusBox) {
      statusBox.classList.toggle("is-online", online);
      statusBox.classList.toggle("is-offline", !online);
    }
    if (statusLabel) {
      statusLabel.textContent = online ? "Online" : "Offline — changes are queued";
    }
  }

  function campaignIds(state) {
    return Object.keys(state.sheets);
  }

  function currentCampaignId(state) {
    if (state.lastCampaignId && state.sheets[state.lastCampaignId]) {
      return state.lastCampaignId;
    }
    return campaignIds(state)[0] || null;
  }

  function describeOperation(operation) {
    if (operation.type === "FLOOR_UPDATE") {
      return "Floor " + operation.floorNumber + " — " + operation.bossQuestXp + " boss/quest XP";
    }
    if (operation.type === "ATTEMPT_ADD") {
      return "Floor " + operation.floorNumber + " — " +
          (operation.successful ? "successful" : "failed") +
          (operation.playedAt ? " on " + operation.playedAt : "");
    }
    if (operation.type === "ACHIEVEMENT_ADD") {
      return operation.achievementName + " (+" + operation.xp + " XP, floor " +
          operation.floorNumber + ")";
    }
    return "Queued change";
  }

  function queueOperation(operation) {
    var state = readState();
    state.queue.push(operation);
    state.lastCampaignId = operation.campaignId;
    if (!writeState(state)) {
      return;
    }
    render();
    if (navigator.onLine) {
      syncAll();
    }
  }

  function removeOperation(id) {
    var state = readState();
    state.queue = state.queue.filter(function (operation) {
      return operation.id !== id;
    });
    writeState(state);
    render();
  }

  function applySyncResult(campaignId, response) {
    var state = readState();
    var statuses = {};
    (response.results || []).forEach(function (result) {
      statuses[result.id] = result;
    });

    var kept = [];
    var applied = 0;
    state.queue.forEach(function (operation) {
      if (operation.campaignId !== campaignId) {
        kept.push(operation);
        return;
      }
      var result = statuses[operation.id];
      if (!result) {
        kept.push(operation);
      } else if (result.status === "FAILED") {
        operation.error = result.message || "This change could not be saved";
        kept.push(operation);
      } else {
        applied += 1;
      }
    });
    state.queue = kept;

    if (response.sheet) {
      state.sheets[campaignId] = {
        sheet: response.sheet,
        cachedAt: Date.now()
      };
      state.lastCampaignId = campaignId;
    }
    writeState(state);
    return applied;
  }

  function readCookie(name) {
    var match = document.cookie.match(new RegExp("(?:^|; )" + name + "=([^;]*)"));
    return match ? decodeURIComponent(match[1]) : null;
  }

  /*
   * Spring Security keeps CSRF on for the JSON API. Use the non-HttpOnly
   * XSRF-TOKEN cookie when it exists; otherwise ask the API for a token, which
   * also makes Spring write the cookie for next time.
   */
  function csrfToken() {
    var existing = readCookie("XSRF-TOKEN");
    if (existing) {
      return Promise.resolve(existing);
    }
    return fetch("/api/offline/csrf", {
      credentials: "same-origin",
      headers: { Accept: "application/json" }
    }).then(function (response) {
      if (response.status === 401 || response.status === 403) {
        throw new Error("Your session expired. Sign in again to sync your changes.");
      }
      if (!response.ok) {
        throw new Error("The queued changes could not be synced.");
      }
      return response.json();
    }).then(function (body) {
      return body && body.token ? body.token : readCookie("XSRF-TOKEN");
    });
  }

  function syncCampaign(campaignId, operations) {
    var payload = {
      campaignId: campaignId,
      operations: operations.map(function (operation) {
        return {
          id: operation.id,
          type: operation.type,
          floorNumber: operation.floorNumber,
          bossQuestXp: operation.bossQuestXp,
          notes: operation.notes,
          playedAt: operation.playedAt,
          successful: operation.successful,
          achievementName: operation.achievementName,
          xp: operation.xp,
          completedAt: operation.completedAt
        };
      })
    };

    return csrfToken().then(function (token) {
      var headers = {
        "Content-Type": "application/json",
        Accept: "application/json"
      };
      if (token) {
        headers["X-XSRF-TOKEN"] = token;
      }
      return fetch("/api/offline/sync", {
        method: "POST",
        credentials: "same-origin",
        headers: headers,
        body: JSON.stringify(payload)
      });
    }).then(function (response) {
      if (response.status === 401 || response.status === 403) {
        throw new Error("Your session expired. Sign in again to sync your changes.");
      }
      if (!response.ok) {
        throw new Error("The queued changes could not be synced.");
      }
      return response.json();
    }).then(function (response) {
      return applySyncResult(campaignId, response);
    });
  }

  function syncAll() {
    if (syncing || !navigator.onLine) {
      return Promise.resolve();
    }
    var state = readState();
    if (state.queue.length === 0) {
      return Promise.resolve();
    }

    var groups = {};
    state.queue.forEach(function (operation) {
      var id = operation.campaignId;
      if (!groups[id]) {
        groups[id] = [];
      }
      groups[id].push(operation);
    });

    var campaignIdsToSync = Object.keys(groups);
    syncing = true;
    var applied = 0;

    var chain = campaignIdsToSync.reduce(function (previous, campaignId) {
      return previous.then(function () {
        return syncCampaign(campaignId, groups[campaignId]).then(function (count) {
          applied += count || 0;
        });
      });
    }, Promise.resolve());

    return chain.then(function () {
      syncing = false;
      if (applied > 0) {
        toast(applied === 1 ? "Change synced." : applied + " changes synced.");
      }
      render();
    }).catch(function (error) {
      syncing = false;
      toast(error && error.message ? error.message : "The queued changes could not be synced.");
      render();
    });
  }

  function renderEmpty() {
    var empty = el("section", "offline-card offline-empty");
    empty.appendChild(el("h1", null, "No sheet saved on this device yet"));
    empty.appendChild(el("p", null,
        "Open a campaign while you are online once. This device will keep the " +
        "last sheet it saw so you can record floors, attempts, and achievements " +
        "without a connection."));
    empty.appendChild(button("Go to campaigns", "offline-button is-primary", function () {
      window.location.href = "/campaigns";
    }));
    app.appendChild(empty);
  }

  function renderToolbar(state, ids, campaignId, sheet) {
    var header = el("section", "offline-card offline-toolbar");
    var titleRow = el("div", "offline-title-row");
    var title = el("div", "offline-title");
    title.appendChild(el("p", "offline-eyebrow", "Offline sheet"));
    title.appendChild(el("h1", null, sheet.partyName || "Campaign"));
    titleRow.appendChild(title);

    if (ids.length > 1) {
      var picker = el("label", "offline-field offline-campaign-picker");
      picker.appendChild(el("span", null, "Campaign"));
      var select = el("select");
      ids.forEach(function (id) {
        var candidate = state.sheets[id].sheet;
        var option = el("option", null, candidate.partyName || id);
        option.value = id;
        if (id === campaignId) {
          option.selected = true;
        }
        select.appendChild(option);
      });
      select.addEventListener("change", function () {
        var next = readState();
        next.lastCampaignId = select.value;
        writeState(next);
        render();
      });
      picker.appendChild(select);
      titleRow.appendChild(picker);
    }
    header.appendChild(titleRow);

    var scores = el("div", "offline-scores");
    scores.appendChild(score("Available XP", sheet.availableXp));
    scores.appendChild(score("Final score", sheet.finalScore));
    header.appendChild(scores);

    var cached = state.sheets[campaignId];
    if (cached && cached.cachedAt) {
      header.appendChild(el("p", "offline-cached",
          "Cached " + new Date(cached.cachedAt).toLocaleString()));
    }
    if (!sheet.canEdit) {
      header.appendChild(el("p", "offline-note",
          "You can view this campaign offline, but only owners and editors can queue changes."));
    }
    return header;
  }

  function score(label, value) {
    var box = el("div", "offline-score");
    box.appendChild(el("span", "offline-score-label", label));
    box.appendChild(el("strong", "offline-score-value", value));
    return box;
  }

  function renderFloors(sheet) {
    var section = el("section", "offline-card");
    section.appendChild(el("h2", null, "Floors"));
    var list = el("div", "offline-floors");
    (sheet.floors || []).forEach(function (floor) {
      var row = el("div", "offline-floor" + (floor.completed ? " is-complete" : ""));
      var head = el("div", "offline-floor-head");
      head.appendChild(el("span", "offline-floor-number", "Floor " + floor.floorNumber));
      if (floor.completed) {
        head.appendChild(el("span", "offline-badge", "cleared"));
      }
      head.appendChild(el("span", "offline-floor-score", floor.floorScore + " XP"));
      row.appendChild(head);
      row.appendChild(el("p", "offline-floor-meta",
          "Boss/quest " + floor.bossQuestXp + " XP · " + floor.defeats + " defeats · " +
          floor.attemptCount + " attempts · " + floor.achievementCount + " achievements"));
      if (floor.notes) {
        row.appendChild(el("p", "offline-floor-notes", floor.notes));
      }
      list.appendChild(row);
    });
    section.appendChild(list);
    return section;
  }

  function renderQueue(state, campaignId) {
    var queued = state.queue.filter(function (operation) {
      return operation.campaignId === campaignId;
    });
    var otherCount = state.queue.length - queued.length;
    var section = el("section", "offline-card offline-queue");
    var head = el("div", "offline-queue-head");
    head.appendChild(el("h2", null, "Waiting to sync (" + state.queue.length + ")"));
    if (state.queue.length > 0 && navigator.onLine) {
      head.appendChild(button(syncing ? "Syncing…" : "Sync now",
          "offline-button is-small", syncAll));
    }
    section.appendChild(head);

    if (state.queue.length === 0) {
      section.appendChild(el("p", "offline-note", "Everything on this device is synced."));
      return section;
    }
    if (otherCount > 0) {
      section.appendChild(el("p", "offline-note",
          otherCount + " queued change(s) belong to another campaign."));
    }

    var list = el("ul", "offline-queue-list");
    queued.forEach(function (operation) {
      var item = el("li", "offline-queue-item");
      var text = el("div", "offline-queue-text");
      text.appendChild(el("span", null, describeOperation(operation)));
      if (operation.error) {
        text.appendChild(el("span", "offline-error", operation.error));
      }
      item.appendChild(text);
      item.appendChild(button("Remove", "offline-button is-small is-ghost", function () {
        removeOperation(operation.id);
      }));
      list.appendChild(item);
    });
    section.appendChild(list);
    return section;
  }

  function field(label, control, hint) {
    var wrapper = el("label", "offline-field");
    wrapper.appendChild(el("span", null, label));
    wrapper.appendChild(control);
    if (hint) {
      wrapper.appendChild(el("small", null, hint));
    }
    return wrapper;
  }

  function floorSelect(sheet) {
    var select = el("select");
    (sheet.floors || []).forEach(function (floor) {
      var option = el("option", null, "Floor " + floor.floorNumber +
          (floor.completed ? " (cleared)" : ""));
      option.value = String(floor.floorNumber);
      select.appendChild(option);
    });
    return select;
  }

  function floorForm(sheet, campaignId) {
    var form = el("form", "offline-form");
    form.appendChild(el("h3", null, "Floor boss and quest XP"));
    var select = floorSelect(sheet);
    var xp = el("input");
    xp.type = "number";
    xp.min = "0";
    xp.required = true;
    var notes = el("textarea");
    notes.rows = 2;
    notes.placeholder = "What happened on this floor?";

    function loadFloor() {
      var floor = (sheet.floors || []).filter(function (candidate) {
        return String(candidate.floorNumber) === select.value;
      })[0];
      if (floor) {
        xp.value = String(floor.bossQuestXp);
        notes.value = floor.notes || "";
      }
    }
    select.addEventListener("change", loadFloor);
    loadFloor();

    form.appendChild(field("Floor", select));
    form.appendChild(field("Boss and quest XP", xp));
    form.appendChild(field("Notes", notes));
    var submit = el("button", "offline-button is-primary", "Queue floor update");
    submit.type = "submit";
    form.appendChild(submit);

    form.addEventListener("submit", function (event) {
      event.preventDefault();
      var value = Number(xp.value);
      if (!Number.isInteger(value) || value < 0) {
        toast("Boss and quest XP must be a whole number of 0 or more.");
        return;
      }
      queueOperation({
        id: newId(),
        campaignId: campaignId,
        type: "FLOOR_UPDATE",
        floorNumber: Number(select.value),
        bossQuestXp: value,
        notes: notes.value.trim()
      });
    });
    return form;
  }

  function attemptForm(sheet, campaignId) {
    var form = el("form", "offline-form");
    form.appendChild(el("h3", null, "Session attempt"));
    var select = floorSelect(sheet);
    var playedAt = el("input");
    playedAt.type = "date";
    playedAt.value = today();
    playedAt.required = true;
    var result = el("select");
    var win = el("option", null, "Successful");
    win.value = "true";
    var loss = el("option", null, "Failed");
    loss.value = "false";
    result.appendChild(win);
    result.appendChild(loss);
    var notes = el("textarea");
    notes.rows = 2;
    notes.placeholder = "Optional note";

    form.appendChild(field("Floor", select));
    form.appendChild(field("Played on", playedAt));
    form.appendChild(field("Result", result));
    form.appendChild(field("Notes", notes));
    var submit = el("button", "offline-button is-primary", "Queue attempt");
    submit.type = "submit";
    form.appendChild(submit);

    form.addEventListener("submit", function (event) {
      event.preventDefault();
      if (!playedAt.value) {
        toast("Pick the date you played.");
        return;
      }
      queueOperation({
        id: newId(),
        campaignId: campaignId,
        type: "ATTEMPT_ADD",
        floorNumber: Number(select.value),
        playedAt: playedAt.value,
        successful: result.value === "true",
        notes: notes.value.trim()
      });
    });
    return form;
  }

  function achievementForm(sheet, campaignId) {
    var form = el("form", "offline-form");
    form.appendChild(el("h3", null, "Achievement"));
    var select = floorSelect(sheet);
    var name = el("input");
    name.type = "text";
    name.placeholder = "Achievement name";
    name.required = true;
    var xp = el("input");
    xp.type = "number";
    xp.min = "0";
    xp.required = true;
    var completedAt = el("input");
    completedAt.type = "date";
    completedAt.value = today();
    completedAt.required = true;

    form.appendChild(field("Floor", select));
    form.appendChild(field("Achievement", name));
    form.appendChild(field("XP", xp));
    form.appendChild(field("Completed on", completedAt));
    var submit = el("button", "offline-button is-primary", "Queue achievement");
    submit.type = "submit";
    form.appendChild(submit);

    form.addEventListener("submit", function (event) {
      event.preventDefault();
      var value = Number(xp.value);
      if (!name.value.trim()) {
        toast("Give the achievement a name.");
        return;
      }
      if (!Number.isInteger(value) || value < 0) {
        toast("Achievement XP must be a whole number of 0 or more.");
        return;
      }
      queueOperation({
        id: newId(),
        campaignId: campaignId,
        type: "ACHIEVEMENT_ADD",
        floorNumber: Number(select.value),
        achievementName: name.value.trim(),
        xp: value,
        completedAt: completedAt.value
      });
    });
    return form;
  }

  function renderForms(state, sheet, campaignId) {
    var section = el("section", "offline-card");
    section.appendChild(el("h2", null, "Record a session"));
    section.appendChild(el("p", "offline-note",
        "Changes save on this device immediately and sync automatically when " +
        "the connection returns."));
    var grid = el("div", "offline-form-grid");
    grid.appendChild(floorForm(sheet, campaignId));
    grid.appendChild(attemptForm(sheet, campaignId));
    grid.appendChild(achievementForm(sheet, campaignId));
    section.appendChild(grid);
    return section;
  }

  function render() {
    updateConnection();
    var state = readState();
    app.innerHTML = "";

    var ids = campaignIds(state);
    if (ids.length === 0) {
      renderEmpty();
      return;
    }

    var campaignId = currentCampaignId(state);
    var sheet = state.sheets[campaignId].sheet;
    app.appendChild(renderToolbar(state, ids, campaignId, sheet));
    app.appendChild(renderFloors(sheet));
    app.appendChild(renderQueue(state, campaignId));
    if (sheet.canEdit) {
      app.appendChild(renderForms(state, sheet, campaignId));
    }
  }

  window.addEventListener("online", function () {
    render();
    syncAll();
  });
  window.addEventListener("offline", updateConnection);
  document.addEventListener("visibilitychange", function () {
    if (document.visibilityState === "visible") {
      render();
      syncAll();
    }
  });

  render();
  if (navigator.onLine) {
    syncAll();
  }
})();
