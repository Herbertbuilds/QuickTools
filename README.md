# QuickTools

Five Quick Settings tiles for Android in one small app: caffeine, screen
timeout, network mode, free RAM, and clear caches. Plain Kotlin, no Compose,
no AndroidX. The debug APK is about 1 MB.

QuickTools was built for a Samsung Galaxy A07 running Android 17, with
[Shizuku](https://shizuku.rikka.app/) providing the privileged actions. No root.

![QuickTools](docs/screenshot.png)

## Download

The latest APK is on the [Releases](https://github.com/Herbertbuilds/QuickTools/releases)
page. The first build is a debug-signed APK for personal sideloading.

## Tiles

The current state is shown as the tile subtitle. One UI only draws labels and
subtitles inside the tiles card, not in the round icon grid.

- **Caffeine** — pins the screen timeout to the maximum value; turning it off
  restores the timeout from before it was enabled.
- **Timeout** — cycles 15 s, 30 s, 1 min, 2 min, 5 min, 10 min, 30 min.
- **Network** — cycles the modes kept in the app (4G only, Prefer 4G, Prefer
  3G; order is fixed) and applies the same mode to the chosen SIM: Data, SIM 1,
  SIM 2, or both. Configure it in the *Network tile* card; the subtitle shows
  the current mode and target, for example `Pref 4G · Data`.
- **Free RAM** — runs `am kill-all`; subtitle shows available MB, then
  `Cleared`.
- **Clear caches** — runs `pm trim-caches`; subtitle changes to `Cleared`.
  Apps that are currently running can keep their caches, so this frees what
  the system is able to trim at that moment, not necessarily every app's
  cache directory.

## Requirements

- Android 8.0 (API 26) or newer. Tile subtitles need Android 10 or newer.
- Shizuku, or a compatible fork, running on the device. Developed and tested
  with the Shevery fork (`com.hamondev.shevery`); upstream Shizuku is also
  supported.
- The **Modify system settings** permission, for the caffeine and timeout
  tiles.

No root is required.

## Setup

1. Install and start Shizuku (or a compatible fork).
2. Install QuickTools and open it.
3. Grant **Modify system settings** from the permissions card.
4. Grant Shizuku access. On Shevery with whitelist mode enabled, switch
   QuickTools to *Allowed* under *Manage apps*.
5. Open the Quick Settings edit screen and add the five tiles.

## How the privileged actions work

- Network: `cmd phone set-allowed-network-types-for-users -s <slot> <mask>`,
  where `<mask>` is a binary string (`4096` = LTE only, `392191` = GSM/WCDMA/
  LTE, `125951` = GSM/WCDMA) and `<slot>` is the selected SIM slot — resolved
  from the current data SIM for the *Data* target, otherwise 0, 1, or both.
- RAM: `am kill-all`
- Caches: `pm trim-caches 999999999999`

The commands run as the shell identity through Shizuku, so they are never
built from free-form input.

The `ITelephony` binder route was tried first; Android 17 changed
`setAllowedNetworkTypesForReason` to take a fourth `opPackageName` argument, and
the platform's own phone command is simpler and version-proof.

## Build

You need JDK 17 or newer and Android SDK 37. Point `local.properties` at the
SDK, or export `ANDROID_HOME`.

```sh
export JAVA_HOME=/path/to/jdk-17-or-newer
export ANDROID_HOME=/path/to/Android/Sdk
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Security

- No `INTERNET` permission: the app cannot send data anywhere.
- No telemetry, analytics, ads, or backup (`allowBackup="false"`).
- Network, RAM and cache actions run only after a tap and only when Shizuku
  access is granted.
- Network commands are built from fixed modes and SIM slots, never from
  free-form input.
- The tile services are exported only with the system-only
  `BIND_QUICK_SETTINGS_TILE` permission.
- Shizuku is the trust boundary: granting it gives QuickTools shell-level
  access. Review any build before granting it.

## Credits

QuickTools is my idea and design. OpenCode assisted with the coding logic and
implementation.

- **Herbert Jantjies** ([@Herbertbuilds](https://github.com/Herbertbuilds)) —
  idea, design, testing
- **OpenCode** — coding assistance

The network-mode switching concept was inspired by NetToggle (GPL-3); this is
an independent implementation.

## License

MIT — see [LICENSE](LICENSE).
