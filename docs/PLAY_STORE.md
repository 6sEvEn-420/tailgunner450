# Play Store Readiness

TailGunner is currently distributed as source code (and unminified, debug-signed personal sideload
builds). Moving to Google Play is a deliberate future milestone, not an active listing. This guide
records every requirement, policy boundary, and open engineering task needed before submitting to
Play.

## Honest policy blockers to resolve first

Several APIs that make the current sideloaded version work face strict Google Play review or are
disallowed for general distribution:

| API / component | Current use | Play Store status | Required path before submission |
| --- | --- | --- | --- |
| **Shizuku (`PrivilegedService`)** | Creates a private trusted virtual display (`2400×1140 @ 210 dpi`), moves Google Maps onto it, injects zoom/compass gestures, turns the panel off for Ride Lock | Requires a separate user-installed ADB-privileged app and hidden Android APIs | Keep as a sideload / GitHub Releases edition, or ship a Play-compliant flavor using only documented APIs (turn-by-turn notification projection + home/media/calls without hidden-display injection) |
| **`BIND_ACCESSIBILITY_SERVICE`** (`MapsLayersAccessibilityService`) | Optional Google Maps-only shortcut toggling *Traffic* and *Raised buildings* | Play restricts AccessibilityService to accessibility tools or explicitly approved core uses; requires video declaration | Remove from the Play flavor (or gate behind explicit prominent disclosure + Play declaration review) |
| **`ANSWER_PHONE_CALLS` & `READ_PHONE_STATE`** | Optional incoming-call pill state and answer/decline action | Restricted permissions requiring a Call/Default Phone handler declaration | Remove from Play flavor unless Play approves the rider hands-free call-control justification; notification-based call alerts remain available |
| **`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`** | Keeps long rides alive without OEM Doze killing the stream | Restricted; requires policy justification for core continuous-use functionality | Justify as a foreground navigation-companion app, or guide users to system settings manually |
| **`FOREGROUND_SERVICE_SPECIAL_USE`** | `RideService` streams to the Tripper Dash over local Wi-Fi | Requires a Play Console declaration describing the user-initiated projection use case and demo video | Prepare declaration + video demonstrating the user-started ride stream |
| **Trademarks & naming** | App references Royal Enfield Guerrilla 450 and Tripper Dash | Must not imply official affiliation or reuse protected marks | Keep "Unofficial" clearly in title/description; review `TailGunner` name and `Chrome Monolith` icon against trademark registries before store publication |

Because of Shizuku and hidden APIs, **the practical store strategy is two build flavors**:
- **`sideload` (current codebase):** full hidden-display Google Maps projection, Ride Lock, and
  optional Layers shortcut via Shizuku.
- **`play` (future flavor):** Play-policy-clean build focusing on themes, custom wallpapers, album
  art mode, turn-by-turn notification cards, media control, and local Wi-Fi dash streaming without
  Shizuku, hidden APIs, `BIND_ACCESSIBILITY_SERVICE`, or `ANSWER_PHONE_CALLS`.

## Technical release checklist

- [ ] **Upload keystore & Play App Signing:** generate a dedicated release keystore stored **outside**
      the repository; never ship a debug-signed APK to Play. Configure signing via local
      environment variables or CI secrets.
- [ ] **R8 / ProGuard shrinking:** enable `isMinifyEnabled = true` and `isShrinkResources = true`
      for the Play release build using [`app/proguard-rules.pro`](../app/proguard-rules.pro), then run
      the full Robolectric suite and an on-device smoke test covering AIDL binding, MediaCodec,
      theme films, notifications, and crash-free startup.
- [ ] **App Bundle (`.aab`):** build with `./gradlew bundleRelease` instead of APK for Play upload.
- [ ] **Asset delivery for theme films:** the 11 bundled `1052×600` MP4 loops add `47.74 MB`
      uncompressed to `res/raw/`. Either use **Play Asset Delivery** (install-time or on-demand pack
      per theme) or ship `526×300` dash-native loops (~12–15 MB) inside the base bundle to stay fast
      on cellular downloads.
- [ ] **Target API level:** `targetSdk = 36` meets current Play requirements; re-check annual API
      level deadlines before each upload.
- [ ] **16 KB page-size alignment:** verify any bundled native libraries (none authored by this
      project; re-check dependencies after upgrades).
- [ ] **Strict error handling & ANR budget:** verify startup time, background service stops, and
      thermal stepping on Android 14–17 devices (not only one test handset).

## Data Safety form mapping (current codebase)

| Data type | Collected? | Shared with third parties? | Notes |
| --- | --- | --- | --- |
| **Approximate location** | Ephemeral (in-app / weather call) | Sent only to Open-Meteo (rounded to ~1 km, 2 decimals) | Used for Wi-Fi scan + ambient temp byte; never stored on a project server |
| **Precise location** | No (not transmitted) | No | Used locally on-device for Android Wi-Fi scanning only |
| **Notifications / media metadata** | Processed on-device only | No | Never stored persistently, never uploaded; album art lives in memory only |
| **Photos and videos (custom wallpaper library)** | Imported on-device only; video is copied to app-private storage and audio is never played | No | Stored privately inside app storage (`files/wallpapers/` with `index.json` and generated video posters) |
| **Account, analytics, crash logs, ads** | No | No | Zero accounts, zero SDK trackers, `allowBackup="false"` |

A hosted HTTPS copy of [`PRIVACY.md`](PRIVACY.md) is required in Play Console before submission.

## Store listing assets checklist

- [ ] App icon: `512×512` PNG (`design/icon/tailgunner-icon-512.png`, original Chrome Monolith)
- [ ] Feature graphic: `1024×500` PNG (Chrome Monolith style adapted from `design/brand/`)
- [ ] Phone screenshots (min 2, ideally 4–8 at 16:9 / 9:16): Ride tab, Dash theme shelf, live
      video preview, Album art mode, Simulator readout, Stick controls
- [ ] Privacy policy URL pointing to published `PRIVACY.md`
- [ ] Content rating questionnaire & accurate motorcycle-safety disclaimer (adjust settings only
      when parked)
