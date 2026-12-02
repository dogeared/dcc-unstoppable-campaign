# iPhone field test plan

Manual QA for every input, dropdown, checkbox, and date picker in the app on
iOS Safari. Written for the 1.1.1 build: the achievement name is a plain text
field, the ComboBox input-mode hack is gone, and invite links use derived
tokens.

## Setup

- Device: iPhone on the same Wi-Fi as the Mac, with the mkcert root CA trusted.
- URL: `https://dcc-unstoppable.dev.dogeared.dev`.
- Sign in as the campaign owner.
- Create a throwaway campaign for destructive steps: mode switches, deletes,
  revoked invites.
- Use a **2-player co-op** campaign for most of the pass (it exposes the most
  fields) and a **solo** campaign for the Player-hiding checks.
- Optional but useful: connect the iPhone to the Mac, enable Safari's Develop
  menu, open *Develop → [iPhone] → [page]*, and confirm no input carries
  `inputmode="none"`. That catches the 1.0.2 keyboard regression directly.

## Control inventory

There are no `ComboBox`es in app code. Every dropdown is a Vaadin `Select`,
which opens a mobile-friendly option overlay.

| Control type | Where it appears |
| --- | --- |
| `Select` (dropdown) | Difficulty, starting character, achievement floor, purchase player/benefit/deck slot, invite role |
| `TextField` / `IntegerField` / `TextArea` | Party name, crawler/race/class, signatures, card/upgrade names, notes, XP, invite days, share URL |
| `Checkbox` / `RadioButtonGroup` / `DatePicker` | Floor cleared, deck flags, public link, solo/co-op, completed/played dates |

---

## 0. Global checks

Run these first, then spot-check them on every screen.

| ID | Test | Expected |
| --- | --- | --- |
| G1 | Tap each text field once | Keyboard opens on the **first tap**, cursor visible |
| G2 | Scroll while the keyboard is up | Focused field scrolls above the keyboard; no sideways jump |
| G3 | Dismiss the keyboard, tap the same field again | Keyboard reopens reliably |
| G4 | Double-tap a field or the page | No accidental zoom |
| G5 | Rotate to landscape and back | Values preserved; layout reflows; nothing clipped |
| G6 | Open each `Select` | Overlay is fully visible, not behind the keyboard; selection closes it and shows the value |
| G7 | Reopen a `Select` and pick the current value | Overlay closes; no error |
| G8 | In each dialog, reach the footer | Save/Cancel visible and tappable; tall dialogs scroll internally |
| G9 | Tap outside a dialog | Nothing destructive happens; use Cancel to dismiss |
| G10 | Editor tab bar | All tabs reachable by horizontal swipe; selected tab survives a save/reload |
| G11 | Reload after each save | Values persist |
| G12 | Watch for a toast after every save | Green success toast or a readable red error toast |

---

## 1. New campaign — `/campaigns/new`

| ID | Field | Steps | Expected |
| --- | --- | --- | --- |
| N1 | Party name (`TextField`, required, max 120) | Tap once, type | Keyboard opens first tap; placeholder "The brave and the doomed" |
| N2 | Party name | Clear the field | **Create campaign** becomes disabled |
| N3 | Party name | Enter only spaces | Create stays disabled |
| N4 | Party name | Paste more than 120 characters | Truncated at 120 |
| N5 | Difficulty (`Select`) | Open, pick Hard | Four options listed; overlay closes; Hard shown |
| N6 | Players (`RadioButtonGroup`) | Tap the label text, not just the dot | Selection changes; tap target is comfortable |
| N7 | Players | Pick 2-player co-op | Helper explains solo hides Player 2 |
| N8 | Create campaign | Tap with a valid name | Navigates to the editor with the chosen settings |

---

## 2. Editor → Party tab

| ID | Field | Steps | Expected |
| --- | --- | --- | --- |
| P1 | Party name (`TextField`) | Retype, Save party | Name saved; header and sheet update |
| P2 | Party name | Save empty/whitespace name | Red toast; nothing changes |
| P3 | Difficulty (`Select`) | Change through each value, Save | Persists; header chip updates |
| P4 | Players (`RadioButtonGroup`) | Switch co-op → solo | "Switch to solo?" confirmation opens |
| P5 | Switch-to-solo dialog | Cancel | Radio snaps back; nothing deleted |
| P6 | Switch-to-solo dialog | Confirm on a throwaway co-op campaign | Player 2, deck, and purchases are deleted; tab becomes "Player" |
| P7 | Players | Switch solo → co-op, Save | Player 2 re-seeded with 14 deck slots |
| P8 | Campaign status | Mark complete, then Reopen | Status chip changes; editing remains allowed |

---

## 3. Editor → Players tab

| ID | Field | Steps | Expected |
| --- | --- | --- | --- |
| U1 | Starting character (`Select`, empty allowed) | Open | "No starting character" plus all presets |
| U2 | Starting character | Pick a preset | Saves immediately; crawler and cards fill; helper shows "Starts with: …" |
| U3 | Crawler (`TextField`) with a preset | Tap | Read-only: no keyboard, no cursor |
| U4 | Starting character | Choose "No starting character" | Crawler and cards clear; Crawler editable again |
| U5 | Crawler, Race, Class | Tap once and type | Keyboard opens first tap; saves with **Save player** |
| U6 | Starting health/mana/gold (`IntegerField`, min 0) | Tap +/− repeatedly | Values step; no keyboard needed |
| U7 | Health/mana/gold | Tap the number and type | Numeric keyboard; typed value accepted |
| U8 | Health/mana/gold | Try `-5` or step below 0 | Blocked; never saved |
| U9 | Health/mana/gold | Clear the field, Save | Validation error, not a crash or silent 0 |
| U10 | Signature card 1/2 (`TextField`) | Type and Save | Saved and shown on the sheet |
| U11 | Co-op campaign | Open Players tab | Two cards, "Player 1"/"Player 2" |
| U12 | Solo campaign | Open Players tab | One card labelled "Player" |

---

## 4. Editor → Deck lists tab

| ID | Field | Steps | Expected |
| --- | --- | --- | --- |
| D1 | Per-player grid | Scroll both directions | Readable columns; Edit reachable per row |
| D2 | Card name (`TextField`) | Tap once | Keyboard opens first tap; prefilled with base or current name |
| D3 | Upgrade (`TextField`) | Tap once | Keyboard opens; placeholder visible |
| D4 | Notes (`TextArea`) | Type multiple lines | Multi-line input; footer stays reachable |
| D5 | Notes | Type more than 600 characters | Truncated at 600 |
| D6 | Eliminated / Mastered / Extra starting-hand (`Checkbox`) | Tap box and label | Toggles on/off with a comfortable tap target |
| D7 | Save slot | Save with flags on | Grid and sheet show eliminated/mastered/+ hand chips |
| D8 | Cancel | Change values, Cancel | Nothing saved |

---

## 5. Editor → Floors tab

| ID | Field | Steps | Expected |
| --- | --- | --- | --- |
| F1 | Accordion | Open/close floors | Header taps work; score, defeats, cleared state shown |
| F2 | Boss & quest XP (`IntegerField`, min 0) | Step and type | Both work; negative blocked |
| F3 | Floor notes (`TextArea`, max 600) | Type, Save floor | Toast; accordion score updates |
| F4 | Log attempt → Date played (`DatePicker`) | Tap | iOS picker opens; today preselected; chosen date saved |
| F5 | Date played | Try a future date | Accepted or a clear validation message (record which) |
| F6 | Floor cleared (`Checkbox`) | Log a failed attempt | Defeats +1; floor uncleared; final score −3 |
| F7 | Floor cleared | Log a successful attempt | Floor marked cleared; defeats unchanged |
| F8 | Attempt notes (`TextArea`) | Type with placeholder visible | Placeholder shown; text saved |
| F9 | Attempt row → Edit | Open | Fields prefilled; save updates the row |
| F10 | Attempt row → Delete | Confirm | Row gone; defeats/score recalculated |
| F11 | Delete dialog | Cancel | Nothing deleted |

---

## 6. Editor → Achievements tab (primary regression target)

| ID | Field | Steps | Expected |
| --- | --- | --- | --- |
| A1 | Achievement (`TextField`) | **Tap once and type** | Keyboard opens first tap; no suggestion overlay; every character lands |
| A2 | Achievement | Type spaces/emoji/long text | Trimmed; over 160 characters rejected with a message |
| A3 | Achievement | Read helper | "Each achievement can only be completed once per campaign." |
| A4 | Achievement | Save empty name | Red toast; dialog stays open |
| A5 | Floor (`Select`) | Open | Floors 1–9 labelled "Floor N"; default Floor 1 |
| A6 | XP (`IntegerField`, min 0) | Step and type | Touch-friendly; negative blocked |
| A7 | Completed (`DatePicker`) | Tap | iOS picker opens; defaults to today; change saves |
| A8 | Add achievement | Save a valid one | Dialog closes; row appears; floor and available XP increase |
| A9 | Uniqueness | Repeat a name on another floor, different case | Red toast: already recorded; nothing saved |
| A10 | Edit achievement | Keep same name, change XP | Saves (own name is not a duplicate) |
| A11 | Edit achievement | Rename to another existing name | Red toast; dialog stays open |
| A12 | Edit achievement | Rename to a new name | Saves; grid and sheet update |
| A13 | Delete achievement | Confirm | Row gone; XP removed from that floor |
| A14 | Keyboard | Scroll to footer with keyboard up | Add/Save and Cancel remain tappable |
| A15 | Keyboard | Tap Done, tap the name field again | Keyboard reopens on the first tap |

---

## 7. Editor → Purchases tab

| ID | Field | Steps | Expected |
| --- | --- | --- | --- |
| C1 | Player (`Select`) | Co-op campaign | Both players listed with crawler names; hidden in solo |
| C2 | Benefit (`Select`) | Open | Six benefits with costs 5, 4, 8, 5, X + 1, X + 3 |
| C3 | Benefit | Pick "Eliminate a starting card" | Deck slot visible; X, Upgrade, Card being mastered hidden |
| C4 | Benefit | Pick "Master a level 1/2 card" | Deck slot and Card being mastered visible; X and Upgrade hidden |
| C5 | Benefit | Pick "Extra starting-hand card" | Deck slot visible; others hidden |
| C6 | Benefit | Pick "Keep a Strike… upgrade" | X, Upgrade, Deck slot visible; Card being mastered hidden |
| C7 | Benefit | Pick "Keep a character… upgrade" | Same as C6; preview reads "Cost: X + 3 XP" |
| C8 | X (`IntegerField`, min 0) | Change X | Preview updates immediately (X+1 / X+3); negative blocked |
| C9 | Deck slot (`Select`, empty allowed) | Open | "No deck slot" plus that player's 14 slots |
| C10 | Player (`Select`) | Switch players | Deck slot clears and repopulates |
| C11 | Card being mastered / Upgrade name | Tap when visible | Keyboard opens first tap; values save |
| C12 | Notes (`TextArea`, max 600) | Type, Save | Saved; shown in grid and sheet |
| C13 | Buy benefit | Spend more than available XP | Red toast; nothing recorded |
| C14 | Benefit limits | Buy a second 1-per-player benefit | Red toast (limits 1/1/1/2/unlimited/unlimited) |
| C15 | Delete purchase | Confirm | Removed; available XP increases; deck flags intentionally stay |
| C16 | Cost preview | Try every benefit | Preview always matches the label cost |

---

## 8. Editor → Share tab and Share dialog (owner only)

| ID | Field | Steps | Expected |
| --- | --- | --- | --- |
| S1 | Role (`Select`) | Switch roles | Editor disables **Public link** and forces it off; viewer re-enables |
| S2 | Expires after (days) (`IntegerField`, min 0) | Type 0, 7, 30 | Numeric keyboard; 0 accepted; helper says 0 = never |
| S3 | Public link (`Checkbox`) | Toggle as viewer | Toggles; helper text present |
| S4 | Create invite link | Create | "Invite link ready" dialog with read-only URL |
| S5 | Share this URL (read-only `TextField`) | Tap/long-press | No keyboard; long-press copy menu; URL is `https://dcc…/join/<token>` |
| S6 | Copy button | Tap | "Link copied" toast; paste elsewhere to verify |
| S7 | Invites grid | Inspect rows | Role, visibility, created/expires, status chip |
| S8 | Copy on a pre-1.1.0 invite | Look/tap | Disabled; tooltip explains legacy links can't be recovered |
| S9 | Edit invite | Change role/visibility, Save | Updates immediately; grid refreshes |
| S10 | Revoke invite | Confirm | Status becomes revoked; old link stops working |
| S11 | Sheet view → Share | Open | Same panel in a dialog; scrolls; Close reachable |
| S12 | Non-owner editor | Open sheet | No Share button; Share tab absent |

---

## 9. Read-only sheet and public link

| ID | Test | Expected |
| --- | --- | --- |
| R1 | Open the sheet view | Numbers, chips, deck and attempt lists render; no horizontal page scroll |
| R2 | Public invite in a private tab, signed out | Sheet renders without app shell or edit/share controls |
| R3 | Private invite while signed out | Redirects to Keycloak, returns to the invite URL, accepts it |
| R4 | Accepting an invite | Campaign appears in `/campaigns` with the invited role |

---

## 10. Login (Keycloak)

| ID | Field | Expected |
| --- | --- | --- |
| L1 | Username / Password | First tap opens the keyboard; password masked |
| L2 | Show-password toggle | Toggles reliably on touch |
| L3 | Register / Log in | Navigates and returns to the app |
| L4 | Wrong password | Readable error; focus returns without keyboard weirdness |

---

## 11. Data-integrity spot checks

1. Available XP = sum of floor scores − sum of purchase costs.
2. Spent XP changes only when purchases change.
3. A defeat lowers final score by 3 and does not change available XP.
4. Achievement XP still counts on a failed floor attempt.
5. A successful attempt clears the floor; deleting the last successful attempt reopens it.
6. Two achievements with the same name are impossible in one campaign, regardless of floor or case.
7. Deleting a purchase does not clear deck flags it previously set (intentional).

---

## 12. Bug report format

```
ID: A1
Screen: Editor → Achievements → Add achievement
Device/iOS: iPhone model, iOS version, Safari
Steps: tap Achievement field once
Expected: keyboard opens
Actual: keyboard stays closed until a second tap
Screenshot: (attach)
```

Priority order if time is short: **A1/A15** (keyboard regression), **G1/G6**
(keyboard and dropdowns everywhere), **C3–C8** (conditional purchase fields),
**S1/S5** (invite controls), then the rest.
