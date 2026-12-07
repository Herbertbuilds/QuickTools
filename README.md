<img src="https://capsule-render.vercel.app/api?type=waving&height=180&color=0:00ff9c,100:0d1117&text=QuickTools&fontColor=0d1117&fontSize=48&fontAlign=50&fontAlignY=38&desc=Four%20Quick%20Settings%20tiles%20for%20Android.%20One%20tiny%20app.&descSize=16&descAlignY=60" width="100%" alt="QuickTools" />

<div align="center">

![Android](https://img.shields.io/badge/Android-0d1117?style=for-the-badge&logo=android&logoColor=00ff9c)
![Kotlin](https://img.shields.io/badge/Kotlin-0d1117?style=for-the-badge&logo=kotlin&logoColor=00ff9c)
![Shizuku](https://img.shields.io/badge/Shizuku-no_root-00ff9c?style=for-the-badge&labelColor=0d1117)
![Size](https://img.shields.io/badge/debug_APK-~1_MB-00ff9c?style=for-the-badge)
![License](https://img.shields.io/badge/license-MIT-00ff9c?style=for-the-badge&labelColor=0d1117)

</div>

Caffeine, network mode, free RAM and clear caches, all as Quick Settings tiles. Plain Kotlin, no Compose, no AndroidX. Built and tested on a Samsung Galaxy A07 running Android 17, with [Shizuku](https://shizuku.rikka.app/) providing the privileged actions. **No root.**

![QuickTools](docs/screenshot.png)

## Download

The latest APK is on the [Releases](https://github.com/Herbertbuilds/QuickTools/releases)
page. Builds are signed with a personal release key, so updates install over
each other.

## Tiles

The current state shows as the tile subtitle. One UI only draws labels and subtitles inside the tiles card, not in the round icon grid.

| Tile | Shizuku | What a tap does |
|---|---|---|
| **Caffeine** | No | Pins the screen timeout to the maximum. Turning it off restores the timeout from before it was enabled. |
| **Network** | Yes | Cycles 4G only → Prefer 4G → Prefer 3G (fixed order) and applies the mode to the chosen SIM: Data, SIM 1, SIM 2 or both. Set it up in the *Network tile* card. The subtitle shows mode and target, for example `Pref 4G · Data`. |
| **Free RAM** | Yes | Runs `am kill-all`. The subtitle shows available MB, then re-reads it. |
| **Clear caches** | Yes | Runs `pm trim-caches`. The subtitle changes to `Trimmed`. |

> [!NOTE]
> Apps that are currently running can keep their caches. Clear caches frees what the system is able to trim at that moment, not necessarily every app's cache directory.

## Requirements

- Android 11 (API 30) or newer.
- Shizuku, or a compatible fork, running on the device. Developed and tested with the Shevery fork (`com.hamondev.shevery`). Upstream Shizuku is also supported.
- The **Modify system settings** permission, for the caffeine tile.

## Setup

1. Install and start Shizuku (or a compatible fork).
2. Install QuickTools and open it.
3. Grant **Modify system settings** from the permissions card.
4. Grant Shizuku access. On Shevery with whitelist mode on, switch QuickTools to *Allowed* under *Manage apps*.
5. Open the Quick Settings edit screen and add the four tiles.

## How the privileged actions work

| Action | Command |
|---|---|
| Network | `cmd phone set-allowed-network-types-for-users -s <slot> <mask>` |
| RAM | `am kill-all` |
| Caches | `pm trim-caches 999999999999` |

For the network command, `<mask>` is a binary string (`4096` = LTE only, `392191` = GSM/WCDMA/LTE, `125951` = GSM/WCDMA). `<slot>` is the selected SIM slot, resolved from the current data SIM for the *Data* target, otherwise 0, 1 or both.

The commands run as the shell identity through Shizuku, so they are never built from free-form input.

**Why `cmd phone`?** The `ITelephony` binder route was tried first, but Android 17 changed `setAllowedNetworkTypesForReason` to take a fourth `opPackageName` argument. The platform's own phone command is simpler and survives version changes.

## Build

You need JDK 17 or newer and Android SDK 37. Point `local.properties` at the SDK, or export `ANDROID_HOME`.

```sh
export JAVA_HOME=/path/to/jdk-17-or-newer
export ANDROID_HOME=/path/to/Android/Sdk
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Release builds read the keystore path from `QUICKTOOLS_KEYSTORE`, and the store
and key passwords from `QUICKTOOLS_STOREPASS` / `QUICKTOOLS_KEYPASS`. Without
`QUICKTOOLS_KEYSTORE` the release build falls back to the debug key.

```sh
./gradlew lintDebug testDebugUnitTest assembleRelease
```

## Security

- **No `INTERNET` permission.** The app cannot send data anywhere.
- No telemetry, analytics, ads or backup (`allowBackup="false"`, with matching data-extraction rules for Android 12+).
- Network, RAM and cache actions run only after a tap and only when Shizuku access is granted.
- Network commands are built from fixed modes and SIM slots, never from free-form input.
- The tile services are exported only with the system-only `BIND_QUICK_SETTINGS_TILE` permission.

> [!WARNING]
> Shizuku is the trust boundary. Granting it gives QuickTools shell-level access, so review any build before granting it.

## Credits

QuickTools is my idea and design. OpenCode assisted with the coding logic and implementation.

- **Herbert Jantjies** ([@Herbertbuilds](https://github.com/Herbertbuilds)): idea, design, testing
- **OpenCode**: coding assistance

The network-mode switching concept was inspired by NetToggle (GPL-3). This is an independent implementation.

## License

MIT. See [LICENSE](LICENSE).

<div align="center">
<sub>Built by <a href="https://github.com/Herbertbuilds">Herbert Jantjies</a></sub>
</div>
