# Setup

Everything needed to build TailGunner and prepare the phone. For the controls once you are riding,
see [USAGE.md](USAGE.md); for problems, see [TROUBLESHOOTING.md](TROUBLESHOOTING.md).

## Requirements

- Android 14 or newer phone (API 34+; built against API 36).
- 2026 Guerrilla 450 with Tripper Dash (526×300 stream, round glass).
- [Shizuku](https://shizuku.rikka.app/) running (started via wireless debugging or root) and
  TailGunner allowed in Shizuku — needed for the hidden display, Maps hand-off and Ride Lock.
- Notification access for TailGunner — needed for Maps turns and call alerts.
- Location ("Allow all the time" is **not** required; while-in-use is enough) for the dash status
  GPS icon, Wi-Fi scanning and the local outside temperature; internet (mobile data or Wi-Fi) for
  the Open-Meteo weather query — offline, the last saved reading or the 28 °C fallback is used and
  labelled as such.
- Optional: `READ_PHONE_STATE` + `ANSWER_PHONE_CALLS` for real-call state and the system
  answer/end fallback; battery-optimisation exemption for long rides; the **Maps Layers shortcut**
  accessibility service (Google Maps only) that switches on Maps' Traffic and Raised buildings
  layers when you open Maps yourself; without it the app leaves Google Maps untouched.

## Build

```powershell
# Use a JDK 21 (any JDK 17+ works; Android Studio's bundled JBR 21 is fine).
# If Gradle reports an invalid JAVA_HOME, point it at JDK 21 for this shell:
$env:JAVA_HOME = 'C:\Users\<you>\.jdks\jbr-21.0.11'

.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease lintDebug --console=plain
```

- Debug APK: `app\build\outputs\apk\debug\app-debug.apk`
- Release APK (unminified, debug-signed for personal sideload): `app\build\outputs\apk\release\app-release.apk`

No prebuilt APKs or supported binaries are distributed with this repository. The release build
type is **debug-signed for personal sideloading only** (its signing config intentionally reuses the
debug key); it is not a Play-signed or production release. Build outputs, `local.properties`,
signing keys and IDE caches are ignored by git.

Install with `adb install -r app\build\outputs\apk\debug\app-debug.apk` or copy the APK to the phone.

**Test renders (no phone needed).** `testDebugUnitTest` runs the Robolectric native-graphics tests
and writes real rendered frames into `app/build/theme-sheet/`: every palette at 526×300
(`<id>.png`, `idle-<id>.png`), Full/City/Minimal modes (`mode-*.png`), phone hero and card sheets
(`phone-<id>.png`, `chrome-ride-<id>.png`), Media, Stick controls, landscape panes and
320 dp / 200% font accessibility sheets. Run a single sheet, for example:

```powershell
.\gradlew.bat testDebugUnitTest --tests "com.tailgunner450.app.ThemeRenderTest" --console=plain
```

Robolectric and Compose test artifacts are test-only (`testImplementation`; `ui-test-manifest` is
`debugImplementation` and absent from release). The full test inventory and what each sheet pins
live in [ARCHITECTURE.md](ARCHITECTURE.md) and [VERIFICATION.md](VERIFICATION.md).

## First-time setup

1. **Set up Shizuku with the app's guide.** Shizuku cannot be bundled inside TailGunner: its
   server has to be started through ADB (wireless debugging — no computer needed on Android 11+)
   or root, once per phone reboot. So the app walks you through it instead. On the **Ride** tab
   (until it is ready) and on **Setup** there is a **Set up Shizuku** card with three steps and
   one button for the step you are on:
   - **1 Install** — *Get Shizuku* opens the official download page. After installing it,
     *Check again* (or coming back to the app) moves the card on.
   - **2 Start** — *Open Shizuku* opens the Shizuku app; tap **Start** there. First time: enable
     Developer options → Wireless debugging, then use Shizuku's **Pairing**. After every reboot,
     open Shizuku and tap **Start** again.
   - **3 Allow** — *Allow access* shows Shizuku's permission popup; accept it. (If you declined,
     the card says so; *Try again* retries, or use *Open Shizuku* → TailGunner to allow it
     there.) *Open Shizuku* sits beside it as the manual route.
   The card follows Shizuku's state automatically (when you return to the app and from Shizuku's
   binder callbacks) and turns into **Shizuku helper · Ready** once all three steps are done.
   **Start ride** in real mode moves the current step forward instead of leaving you at a dead
   end; **Simulator** mode never needs Shizuku, Maps or the bike.
2. On **TailGunner → Setup** work down the rest of the checklist:
   - Notification access: enable *TailGunner* in Notification access.
   - Location / Nearby devices (for Wi-Fi scanning), Notifications (so the ride notification shows).
   - Optional: Phone state, Answer calls, Battery optimisation exemption.
   - Optional: **Maps Layers shortcut** — tap **Enable** and turn on *TailGunner · Maps layers*
     in Android's Accessibility screen. The service is scoped to Google Maps only and does the
     Traffic / Raised buildings check the first time you open Maps in a Maps process (about 2 s,
     on the Maps screen you already have open; it never opens Maps itself). Without it TailGunner
     never touches Google Maps; turn those layers on once in Maps' own Layers menu. Android may
     grey out Accessibility for a sideloaded app: open **App info → ⋮ → Allow restricted
     settings**, then enable it. The ride works without it.
3. **Dash → Wallpaper**: optionally add photos or a short MP4 to build a live wallpaper playlist for
   the dash (**Add photos** supports multi-select; focus and zoom sliders appear when photos are
   present). **Themes**: pick a palette and clock format.
4. **Layers (optional shortcut)**: with the Maps Layers shortcut enabled, the first time you
   open Google Maps in each Maps process (on its browse screen, not navigating) the app switches
   on **Traffic** and **Raised buildings**, confirms both and closes the menu. It never opens Maps
   for you; **Start ride** leaves Google Maps closed. Without the shortcut, turn them on once
   yourself: tap the **Layers** icon (stacked diamonds, top right of the map) and set
   **Traffic** and **Raised buildings** (see [Riding](USAGE.md)).
5. In Google Maps: **profile picture → Settings → Navigation → Color scheme** — pick the one that
   matches how you ride: **Automatic** if you keep the dash theme on **Auto** (both then follow
   local sunset/sunrise), or **Night** if you keep the dash on **Dark** (both always dark). Google
   Maps chooses its *navigation* day/night colours from this setting, not from the phone's night
   mode; TailGunner's theme toggle switches the phone's night mode (and with it Maps' menus
   and browsing map when Maps' **Theme** is *Same as device theme*, which is the default).
