# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Fixed

- Saving the editor with a number field left empty (starting health, mana or
  gold, a floor's boss & quest XP, or an achievement's XP) showed a raw Java
  error ("Cannot invoke "java.lang.Integer.intValue()" ..."). It now names the
  empty field, for example "Starting gold is required", and saves nothing.

## [2.2.0] - 2026-12-04

### Added

- A light/dark theme toggle in the header and on the offline page. The choice
  is remembered on the device, and with no saved choice the app follows the
  operating system. The campaign sheet stays ink on parchment in both themes,
  while the surrounding chrome, forms, dialogs, editor, install screen,
  landing page, and offline page switch to a warm parchment light mode.

## [2.1.1] - 2026-12-04

### Fixed

- The mobile floor section could open an empty group when a later floor had
  notes or a zero-XP achievement. The sheet's floor groups only show score,
  defeats, and completion, so those are now the only signals used to choose the
  open group. A campaign with data on floors 1-3 now opens only **Floors 1 - 3**
  even if floors 7-9 have editor-only notes.

## [2.1.0] - 2026-12-04

### Changed

- On screens narrower than 860px the floor table no longer scrolls
  horizontally. It breaks into collapsible groups of three floors, each named
  for its contents (**Floors 1 - 3**, **Floors 4 - 6**, **Floor 7**), and
  repeats the Floor, Floor Score, Defeats, and Completed row labels in every
  group. Only the last group with entered data starts open, matching the
  editor; the others start collapsed so the sheet stays short.
- The grouped layout reflows with the viewport, so portrait, landscape, and
  mid-session rotation all fit without sideways scrolling. Desktop keeps the
  full nine-floor grid.

## [2.0.5] - 2026-12-04

### Changed

- The home screen label is now **DCCU**. The custom PWA registry from 2.0.4 was
  removed: launchers still truncated the long name, and a deliberately short
  label is simpler and predictable on both Android and iOS.
- The app icon now reads **DCC** on top with a centered **U** underneath, both
  at the same size, instead of a large U with a small DCC below it.

## [2.0.4] - 2026-12-04

### Fixed

- The home screen icon is now labelled **DCC Unstoppable** instead of
  **Unstoppable**, so the campaign sheet is not confused with the original
  Unstoppable game. Vaadin truncates a PWA short name to 12 characters, so a
  custom PWA registry preserves the full label in both the web manifest
  (`short_name`, used by Android launchers) and `apple-mobile-web-app-title`
  (used by iOS).

## [2.0.3] - 2026-12-04

### Fixed

- The install UI now detects whether the current browser can actually install
  the app. `beforeinstallprompt` is the only reliable installability signal and
  only Chromium browsers fire it, so Safari and Firefox no longer show a
  one-tap **Install** button that does nothing. Those browsers get a short note
  and the manual steps instead, and the card for the current device is
  highlighted.
- The iPhone and iPad instructions now cover the **Open as Web App** switch.
  It is on by default and should stay on: with it off the home screen icon only
  bookmarks the page and opens inside Safari with the browser bars. iOS 16 and
  earlier have no such switch, and their home screen icons always open as a web
  app.

## [2.0.2] - 2026-12-04

### Fixed

- Signing in no longer ends in an internal error on the campaigns page. The
  Vaadin UI tree holds Spring service references, which Spring exposes as
  proxies that cannot be serialized, so Spring Session could not write the
  `VaadinSession` to Postgres and every UIDL request after login failed with
  `NotSerializableException`. The servlet now keeps the `VaadinSession` (and
  its session lock) in memory through `VaadinSessionStore` and persists only a
  small session token, so the security context still survives a deploy while
  the page is rebuilt fresh on the other side.

## [2.0.1] - 2026-12-04

### Fixed

- The deployed app no longer reloads the page forever instead of rendering it.
  Vaadin loads its session object and mutates it in place, so the JDBC session
  repository now runs with `save-mode: on-get-attribute` and re-serializes the
  Vaadin session on every request. Previously the UI state was never written
  back after the first request, every UIDL call reported the session as
  expired, and the browser retried in a loop. A regression test now drives the
  JDBC repository through a read-modify-write cycle so the save mode cannot
  silently regress.

## [2.0.0] - 2026-12-04

### Added

- Unstoppable is now an installable progressive web app. A dismissible banner
  offers one-tap install where the browser supports it, and a new **Install
  app** page walks through adding it to the home screen on iPhone, Android, and
  desktop. Installed, the sheet opens without browser chrome.
- Session edits work offline. The last sheet you opened is cached on the device,
  and floor boss/quest XP plus notes, attempts, and achievements are queued
  locally when there is no connection. Queued changes sync automatically when
  the browser comes back online, with per-change retry feedback and a manual
  **Sync now** action. Other sheet data is available read-only from the cache.
- Offline sync is idempotent: the device generates an operation id before the
  edit is queued, so a retry after a dropped response cannot apply a change
  twice.
- Sessions now live in Postgres through Spring Session JDBC. A deploy or
  container restart no longer signs everyone out; the Keycloak login and the app
  session both last 30 days. A release may still reset the open Vaadin page, but
  it will not ask you to reauthenticate.

## [1.3.0] - 2026-12-04

### Changed

- Saving a floor no longer collapses the accordion back to floor 1. The floor
  you were editing stays open and shows a temporary `saved` chip.
- The Floors tab opens the highest floor that has saved data when you first
  visit it, instead of always starting at floor 1.
- The sheet's score tile reads `In-progress score` until the campaign is marked
  complete, when it becomes `Final score`.

### Fixed

- Long deck upgrade names (such as "Achievement") no longer push a single row's
  column borders out of alignment on narrow screens. The deck grid now uses
  shrinkable tracks and wraps long words, with tighter type on phones.

## [1.2.3] - 2026-12-03

### Fixed

- The release image build no longer fails when Maven Central rate-limits the
  runner. The Docker build retries dependency resolution with backoff (the
  first 1.2.2 release failed on a `429 Too Many Requests`) and keeps the local
  Maven repository in a BuildKit cache mount.
- The CI test job retries `mvn test` with backoff on the same `429` failures,
  and the test and Snyk jobs restore the Maven repository with a prefix cache
  key so a version bump no longer forces a full re-download.

## [1.2.2] - 2026-12-02

### Changed

- Merged the separate `Snyk` workflow into the `CI` workflow so a merge to
  `main` follows one pipeline: tests and coverage → Snyk scans → publish image
  → deploy. A failing Snyk scan now blocks the image and the deploy.
- Badges publish whenever tests or Snyk fail, so a red build is visible, and a
  new `snyk` badge records the scan result. The version tag only runs when both
  tests and Snyk are green. The weekly scheduled run refreshes the Snyk results
  without publishing or deploying.

## [1.2.1] - 2026-12-02

### Changed

- The **Share** button on the campaign sheet now sits after **Edit sheet** in
  the header action row.
- Invite rows now offer **Copy link** instead of **Copy**, and public invite
  rows add **Copy image**, which copies the direct URL of the sheet preview PNG.
  The invite link dialog shows the copyable preview image URL for public links.

## [1.2.0] - 2026-12-02

### Added

- Public invite links now show the full campaign sheet as a PNG when posted to
  social media, Discord, or anywhere else that reads link previews. The invite
  page carries Open Graph and Twitter card metadata, and
  `/join/{token}/preview.png` renders the complete sheet with Java2D. Only
  usable public links produce a preview: private, expired, and revoked links
  return no metadata and a `404` image. Rendered images are cached in memory for
  five minutes, and conditional requests are answered with `304 Not Modified`.

## [1.1.1] - 2026-12-02

### Fixed

- The achievement name field accepts freeform typing on mobile again. The
  1.0.2 keyboard handling forced ComboBox inputs into `inputmode="none"` and
  only re-enabled typing after a second tap, which left the keyboard closed on
  some devices. The script no longer changes the input mode of any ComboBox.
- The achievement name is now a plain text field. The paper sheet allows each
  achievement to be completed only once per campaign, so the old dropdown
  offered only names that the service was guaranteed to reject. The helper text
  now states the once-per-campaign rule.

## [1.1.0] - 2026-12-01

### Added

- Usable invite links can be copied again from the Share tab, so an owner can
  send the same link to more people without creating a new one.

### Changed

- Expired links are now labelled `expired` instead of sharing the `revoked`
  status, so owners can tell a lapsed link from one they revoked.
- Invite tokens are derived from the invite id and a server secret
  (`INVITE_TOKEN_SECRET`) rather than generated at random. Only the token hash
  is stored, so a database leak still cannot reveal a working link. Links
  created before 1.1.0 keep working but cannot be copied; create a new link.

## [1.0.2] - 2026-12-01

### Fixed

- Dropdowns on mobile no longer open the virtual keyboard as soon as they are
  touched. Fixed-value pickers (difficulty, player, benefit, deck slot, floor,
  role, and starting character) are now select-only and never show a keyboard.
  The freeform achievement name opens its list on the first tap and shows the
  keyboard on a second tap.
- Scrolling the options in a dropdown no longer scrolls the page or dialog
  behind the overlay.

## [1.0.1] - 2026-12-01

### Fixed

- Snyk now scans the npm dependency tree (`package-lock.json`) alongside the
  Maven one, in CI and in the pre-commit hook, so frontend advisories cannot
  slip past the high/critical gate.
- README documents the NAS auto-deploy allowlist. The 1.0.0 Deploy job failed
  with `404 unknown project` because the `dcc-unstoppable-campaign` entry had
  been dropped from `dogeared-central-infra/deploy/projects.json`; the entry is
  restored and the 1.0.0 image is deployed.

## [1.0.0] - 2026-11-30

### Added

- Campaigns are now solo or 2-player co-op. New campaigns default to solo;
  owners can switch modes in the party editor, and switching 2-player co-op
  back to solo warns that Player 2's crawler, deck cards, and purchases will
  be deleted.
- The six premade crawlers (Carl, Donut, Archie, Imani, Katia, and Prepotente)
  are available as starting-character presets. Choosing one fills the crawler
  name and Character Cards A/B/C; clearing it resets both.
- The campaigns list shows each campaign's mode next to its difficulty.

### Changed

- Solo campaigns use a single **Player** tab in the editor, a full-width
  Player panel on the sheet, no Player column in purchase tables, and no
  player picker in the purchase dialog.
- Campaign creation seeds one player for solo campaigns and two for co-op;
  the sheet and deck lists no longer render an empty second player.
- Updated Spring Boot to 4.1.3 and the PostgreSQL JDBC driver to 42.7.15 to
  address security advisories.

## [0.4.0] - 2026-11-09

### Added

- Share links can now be public or private. Private is the default; public
  links can be opened without signing in and render the sheet read-only.
- Owners can edit an existing link to change its role or visibility without
  changing the URL. Editor links are always private.

## [0.3.3] - 2026-11-09

### Changed

- When the footer disclaimers wrap, they now break into three deliberate
  lines: the unofficial-companion notice, the Matt Dinniman notice, and the
  Renegade Game Studios notice. Long lines still wrap as needed.

## [0.3.2] - 2026-11-09

### Changed

- The footer now places the disclaimers on one centered line between the
  author credit and the version, wrapping only when the screen is too narrow.

## [0.3.1] - 2026-11-09

### Changed

- Moved the Matt Dinniman and Renegade Game Studios disclaimers from the
  landing page into the site-wide footer, so they appear on every page.

## [0.3.0] - 2026-11-09

### Added

- The home page now credits Renegade Game Studios alongside the existing
  Matt Dinniman notice.
- Campaign owners can share directly from the campaign sheet with a Share
  action, without opening the editor first.

### Changed

- New invite links default to the Viewer role. Owners can still choose Editor
  when they want the invitee to make changes.

## [0.2.1] - 2026-11-09

### Fixed

- Removing a shared campaign no longer throws
  `Cannot read properties of undefined (reading 'overlay')` in the browser.
  Production builds now load every route's web components at startup, so
  directly opened routes have the dialog component registered before it is
  used.

## [0.2.0] - 2026-11-09

### Added

- Viewers and editors can remove a campaign that was shared with them from
  their campaign list. The card shows a "Remove from list" action with a
  confirmation dialog. Campaign data is untouched, and the user can rejoin
  later with a new invite link.

### Changed

- The local development section of the README now describes how to configure
  any OpenID Connect provider instead of documenting the author's private
  Keycloak and reverse-proxy setup. Keycloak is mentioned as the author's
  provider, with a link to the project.

## [0.1.8] - 2026-11-09

### Fixed

- Invite links now forward to the campaign sheet inside the same request after
  sign-in. Previously the post-login join view triggered a second client-side
  navigation and left the browser on a blank page until it was refreshed.
- The Register button now opens Keycloak's registration endpoint directly.
  The previous `prompt=create` parameter is ignored by older Keycloak releases,
  which showed the sign-in form instead.

## [0.1.7] - 2026-11-09

### Changed

- Regenerated the Vaadin frontend manifest and lock file so local builds no
  longer rewrite `package.json`. The generated `@vaadin/*` dependencies and
  version pins now match the 25.3.5 BOM.

## [0.1.6] - 2026-11-09

### Added

- Site-wide footer crediting `dogeared` with a link to
  <https://github.com/dogeared>, plus the running release version read from the
  build metadata.

## [0.1.5] - 2026-11-09

### Changed

- Production host is now `dcc-unstoppable-campaign.dogeared.dev` in the
  production Keycloak realm, the production compose file, and the deployment
  docs, matching the Cloudflare tunnel hostname and the repository name.

## [0.1.4] - 2026-11-08

### Fixed

- Production compose and environment defaults now use the required
  `nas-shared` external Docker network instead of `tnra-shared`.

## [0.1.3] - 2026-11-08

### Added

- MIT license file and a license section in the README.
- Automatic deployment on `main`: CI publishes the container image to GHCR and
  calls the signed deploy webhook. The deploy step is skipped when the webhook
  secrets are not configured.

## [0.1.2] - 2026-11-08

### Added

- Backend unit and browserless Vaadin view tests bringing line coverage to
  more than 90%, with a JaCoCo `check` gate at 90%.
- Vitest coverage for the frontend browser helpers, with a 90% coverage gate.
- Separate backend and frontend coverage badges.

### Changed

- CI now runs the frontend tests and publishes both coverage badges.

### Fixed

- The version badge now reads the git tag directly instead of a JSON file on
  the `badges` branch.

## [0.1.1] - 2026-11-08

### Added

- CI workflow that runs the tests with JaCoCo coverage, publishes tests,
  coverage, and version badges to a `badges` branch, and tags each new `pom.xml`
  version.
- Snyk workflow (`snyk test` and `snyk code test`) on pushes to `main`, on pull
  requests, and weekly; it fails on high or critical issues.
- `pre-commit` hook that runs both Snyk scans and blocks commits on high or
  critical issues.
- Tests, coverage, and version badges in the README.

### Changed

- Production host is now `dcc-unstoppable.dogeared.dev` in the production
  Keycloak realm, the production compose file, and the deployment docs.

### Fixed

- Critical `jackson-databind` deserialization issue (SNYK-JAVA-TOOLSJACKSONCORE-21761838)
  by pinning Jackson to the patched 3.1.8 patch release.
- Documented and time-boxed the `jaxb-core` XXE ignore in `.snyk`, since no
  fixed release is published yet.

## [0.1.0] - 2026-11-08

### Added

- Spring Boot 4.1 + Vaadin 25 campaign sheet app for *Dungeon Crawler Carl:
  Unstoppable*, built on Java 21 and PostgreSQL 17 with Flyway migrations.
- Keycloak OIDC login through a dedicated `unstoppable-app` client, with a
  custom login/registration theme in the game-asset style.
- Anonymous landing page with **Log in** and **Register** actions; Register
  opens the identity provider's registration form directly.
- Campaign sharing with reusable, role-scoped invite links (owner, editor,
  viewer). Invite tokens are hashed at rest and shown once.
- Paper-faithful read view plus a mobile-first sectioned editor covering party
  details, players, deck slots, floors, achievements, purchases, and sharing.
- XP engine: available XP, spent XP, floor score, defeats penalty, and
  difficulty bonus, with per-player benefit limits.
- Dungeon Crawler Carl-inspired visual system (parchment sheets, crimson
  banners, gold rules, dungeon chrome) with all styles externalized to
  `unstoppable.css` and all browser JavaScript in
  `src/main/frontend/scripts/`.
- Docker and Docker Compose setup for local development and Synology
  deployment behind a Cloudflare tunnel.
- Unit tests covering the campaign totals and service rules.
