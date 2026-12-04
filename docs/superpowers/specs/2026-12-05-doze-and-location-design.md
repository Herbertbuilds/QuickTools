# Doze and location tiles

Design for QuickTools 1.1. Requested in conversation on 2026-12-05: a Doze
tile, and a location tile built on the native location switch.

## Intent

Add two tiles that need a privileged shell, which is what the app already
does through Shizuku: a Doze switch next to Caffeine's screen-awake switch,
and a Location mode switch. Six tiles total.

## Behaviour

### Doze

- Tap: if deep Doze is enabled + light idle disabled, switch both off;
  otherwise switch both back on. Commands:
  `cmd deviceidle disable deep` + `cmd deviceidle enable light`, and the
  reverse. Splitting them means a phone already missing deep Doze can still
  get light idle back instead of flipping the wrong direction.
- State read from `cmd deviceidle enabled deep` and `cmd deviceidle enabled
  light`. The switch counts as on when both are 1, which is the factory
  state.
- Subtitle: `On` / `Off`, which mirrors the platform's own "put device to
  sleep" wording. Active (highlighted) when on.
- Off and on are both reversible by one tap, so no confirmation.

### Location

- One-tap switch, native mode: writes `cmd location set-location-enabled
  true` / `false`. The per-provider mode (Device only / High accuracy) stays
  whatever the user picked in Settings; the tile does not override apps'
  location access either (`appops` is deliberately not touched).
- State read from `cmd location is-location-enabled`.
- Subtitle: `Off` / `On`. The per-provider mode is not readable from shell
  without a `dumpsys` (see Risks), and `cmd location` cannot set it either,
  so the tile does not pretend to know it.
- Turning location **off** on an app that is using it can break navigation
  mid-route, so the tile asks first: the first tap arms the switch and shows
  "Tap again to turn location off"; a second tap within the same listening
  session (or the app's Try it row) applies it.
- Turning it **on** is immediate: there is nothing to lose.

## Tile summary

| Tile | Shizuku | Action |
|---|---|---|
| Doze | Yes | `cmd deviceidle disable deep` + `enable light`, reversed to turn back on |
| Location | Yes | `cmd location set-location-enabled true/false` |

## App changes

- Try it card gains rows for Doze and Location, with the same
  "needs Shizuku" marker.
- Permissions card text stays: "Powers network, RAM and cache actions" →
  becomes "Powers network, Doze, location, RAM and cache actions".
- Tiles card hint: "add the six tiles".

## Non-goals

- Per-provider GPS toggle (Android 12+ merged the GPS switch into location).
- A Doze whitelist editor — `cmd deviceidle whitelist` exists but it is a
  settings-list task, not a one-tap switch.
- A per-provider mode cycle (Off → Device only → High accuracy). It is cheap
  to add later once there is a reliable way to read the provider state; on
  this build that needs a `dumpsys location` parse.

## Risks

- `cmd deviceidle disable all` also disables the deep/light maintenance
  windows; heartbeat traffic resumes when it is re-enabled. The tile's
  subtitle makes the current state obvious.
- `appops` denies apps rather than revoking the permission, and the mode is
  not restorable by reading `get` alone (`allow` leaves inherited entries).
  Out of scope; native mode avoids the question.
- A navigation app can lose its fix the moment location is switched off,
  which is why the first tap only arms.
- Toggling Doze changes battery behaviour until it is switched back. The
  subtitle shows the current state.
