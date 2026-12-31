# Privacy

TailGunner is a local-first personal app. It has no accounts, advertising, analytics, telemetry or
cloud backend, and there is no company operating a service behind it.

## What leaves the phone

| Destination | When | What is sent |
|---|---|---|
| **Open-Meteo** (`api.open-meteo.com`) | Outside-temperature refresh only: at most every 15 minutes, after riding about 25 km, or at ride start if the cache is stale | `latitude` and `longitude` rounded to two decimal places (about 1 km), `current=temperature_2m`, `timezone=auto`. No account, API key, device identifier or ride history. |
| **Official Shizuku download page** | Only when you tap *Get Shizuku* in the setup guide | Nothing; the page opens in your browser. |
| **Tripper Dash on the bike** | During a ride | K1G control packets and an H.264 RTP stream over the bike's local `RE_*` Wi-Fi access point. This is local wireless traffic between your phone and dash, not an internet service. |

Everything else stays on the phone. That includes preferences, selected theme, wallpapers, the latest
weather reading and its approximate place, and debug build tokens. The app makes no other HTTP
requests.

## What stays on the phone

- **Settings and cached weather** live in app-private SharedPreferences. The wallpaper library
  (photos, imported MP4 copies, generated video posters and `index.json`) lives in app-private
  `files/wallpapers/`. `android:allowBackup="false"` keeps both out of Android cloud backup;
  removing a wallpaper deletes its files, and clearing app data deletes everything.
- **Cover art** is decoded from the player's own MediaSession and held in memory only. It is never
  uploaded or written to disk.
- **Maps, media and calls** are read through Android's own notification listener and MediaSession
  APIs. Navigation instructions, caller names and media metadata are drawn on the dash stream and are
  not logged to a server or saved as ride history. Notifications from apps other than Google Maps are
  ignored except for incoming-call detection.
- **Debug builds only** create a random per-install token in app-private `files/debug.token` so local
  `adb` broadcasts can drive test actions. Release builds have no debug receiver and no token.

## Permissions and local helpers

- The **Shizuku helper** is a local privileged process started by Shizuku. It creates the hidden
  virtual display, moves Google Maps onto it, injects stick zoom/compass gestures, restores phone night
  mode, and (if you do not use the accessibility shortcut) checks Maps' Layers menu with
  `uiautomator`. It exposes no arbitrary shell command to the app and talks only to local Android
  services, Maps and the dash.
- The optional **Maps Layers shortcut** is an Android AccessibilityService scoped to Google Maps only.
  While a check runs it reads Maps' window to find the Layers button and the Traffic/Raised buildings
  toggles, taps them if needed, and closes the menu. It does not observe other apps.
- **Location** is used while the app is in use for Wi-Fi scanning, the dash link and rounding the
  coordinate pair for Open-Meteo. `READ_PHONE_STATE` and `ANSWER_PHONE_CALLS` are optional helpers for
  real call state and the answer/end fallback; the call card also works from call notifications alone.

## Third-party apps

Google Maps, Spotify, YouTube Music and any other player or app you use are separate products with
their own privacy policies. TailGunner launches them, reads the navigation/media information they
publish to Android, and on the dash shows the map image Google Maps draws on the hidden display. It
does not receive your Google account credentials.

## Changes and contact

This is a personal open-source project, not a Play Store submission, and there is no data sale or
sharing. If you find a privacy issue, please follow [`../.github/SECURITY.md`](../.github/SECURITY.md) and report it
privately rather than posting personal data in a public issue. Changes to this policy will be recorded
in [`CHANGELOG.md`](../CHANGELOG.md).
