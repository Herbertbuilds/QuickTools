# QuickTools 1.2.1 notes

Keep out of the README; these are the implementation decisions worth knowing
before touching the tiles.

## Caffeine

- Pins `SCREEN_OFF_TIMEOUT` to 24 h and remembers the user's timeout. 24 h, not
  `Int.MAX_VALUE`, so a stored pin can never be mistaken for a real choice and
  restored as forever-screen-on. The pin only has to outlast one awake session.
- If the user changes the timeout in system Settings while caffeine is on, their
  newer value wins on the next turn-off.
- Re-enabling when already pinned keeps the remembered timeout instead of
  overwriting it (crash after write, before save).

## Network tile

- The mode comes from the last applied value. The radio read exists
  (`dataNetworkType`: LTE means 4G was forced, a 3G/2G hit means it fell back)
  but needs `READ_PHONE_STATE`, which QuickTools does not ask for, so it is not
  used unless that changes.
- The tile is active in every mode: highlighting only the forced ones made the
  default "Prefer 4G" look broken.

## Refresh

- Anything that changes what a tile shows calls `Tiles.refreshAll`. Without it
  the panel kept the old subtitle until it happened to rebind. Verified on the
  Galaxy A07: a newly added Caffeine tile shows `On` after caffeine is turned on
  in the app.

## Testing by hand

- Swipe the tiles card down to see subtitles; the icon grid hides them.
- The odd `click-tile` failures over adb are One UI collapsing the panel
  between commands, not tile bugs.

---

`cmd phone set-allowed-network-types-for-users` is reported as "completed" but a
`dataNetworkType` read straight afterwards can still show the old technology.
The shell binary reports success, not the resulting state; re-read later to
confirm.
