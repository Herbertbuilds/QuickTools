# Doze tile

Design for QuickTools 1.1. Requested in conversation on 2026-12-05: a Doze
switch next to Caffeine's screen-awake switch.

## Intent

Caffeine keeps the screen awake; Doze keeps the phone awake with the screen
off (downloads, backups, long audio). Both need to be one tap away.

## Why not location

Location was dropped from this release. A location toggle invites privacy
questions — whether the app reads coordinates, what it sends, why it needs
the permission — even though this design would only flip the master switch
through Shizuku. The app's selling point is that it is small and does not
ask for sensitive access, so the tile is not worth the doubt.

## Behaviour

- Tap: if deep Doze is enabled and light idle is disabled, switch both off;
  otherwise switch both back on. Commands:
  `cmd deviceidle disable deep` + `cmd deviceidle enable light`, and the
  reverse.
- State read from `cmd deviceidle enabled deep` and `cmd deviceidle enabled
  light`; on when both are 1, which is the factory state.
- Subtitle: `On` / `Off`. Active (highlighted) when on.
- Off and on are both reversible by one tap, so no confirmation.

| Tile | Shizuku | Action |
|---|---|---|
| Doze | Yes | `cmd deviceidle disable deep` + `enable light`, reversed to turn back on |

## App changes

- Try it card gains a Doze row, marked "needs Shizuku".
- Permissions card text becomes "Powers Doze, network, RAM and cache actions".
- Tiles card hint: "add the five tiles".

## Non-goals

- A Doze whitelist editor — `cmd deviceidle whitelist` exists but it is a
  settings-list task, not a one-tap switch.
- Location, in any form.

## Risks

- `cmd deviceidle disable deep` also stops the maintenance windows until it
  is re-enabled; the subtitle shows the state.
