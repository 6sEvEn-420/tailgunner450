# Troubleshooting and limits

## Troubleshooting

| Symptom | Likely cause / fix |
|---|---|
| "Android is blocking TailGunner's network" | App info → Mobile data & Wi-Fi → allow network access (some ROMs reset this). |
| Wi-Fi picker never appears | Dash off / out of range, Wi-Fi disabled, or Nearby devices + Location denied. |
| "No answer from the dash" | Ignition off or dash still booting — the app retries automatically. |
| Black/loading dash after "Streaming" | Encoder SPS not accepted; check logcat tag `TailGunnerLink`/`FakeDash` SPS hex is `42 00 29`. |
| Maps projected as a small PiP window | PiP app-op was not blocked (helper refused `appops`); re-check Shizuku. |
| Maps doesn't move to the dash | Check `am stack list` access via Shizuku; see logcat tag `TailGunnerPrivileged`. |
| Ride Lock won't turn panel off | The ROM refused the helper's sleep key (`input keyevent 223`) or something re-lit the screen; Ride Lock stays off, everything else works. On wake, the phone's normal lock screen appears if one is set. |
| "The Shizuku helper didn't start" | Shizuku was stopped (it must be re-started after every phone reboot) or the helper was refused. Check Shizuku shows *Running* and TailGunner is allowed, then start the ride again. |
| Zoom says "Zoom didn't work" | The ROM refused the helper's injected pinch (`TailGunnerPrivileged` log: `pinch: inject failed`). The rest of the ride is unaffected; use Google Maps' own on-screen zoom buttons. |
| Map stays light (or dark) whatever the dash theme | Google Maps navigation chooses its colours from **Maps → Settings → Navigation → Color scheme** (Automatic = local sunset/sunrise, Night = always dark, Day = always light) and, on this phone, ignores the phone's night mode. Set **Night** if you ride with the dash on Dark, **Automatic** if the dash is on Auto. The Setup toggle only switches phone night mode and Maps' app / browsing theme; logcat tag `RideService` logs `maps theme: …`. |
| Traffic colours or raised buildings missing after Start ride | The first ride in a Google Maps process runs its one-time Layers check on the phone (about 2 s with the Maps Layers shortcut, 11–17 s without it; see Real ride step 3). If Maps was already navigating when you tapped Start ride, the app leaves Maps unchanged; exit navigation, return to Maps' browse screen and start the ride again. On the very first ride with a new dash, an Android Wi-Fi picker in front can make the helper log `not in front` and skip the check; pick the dash and it runs on the next ride. Logcat tags `MapsLayersAccess` (shortcut) and `TailGunnerPrivileged` (`maps layers: …`) print each step, its timing and any reason Maps was left alone (`not browsing`, `not in front`, `could not confirm both layers`). If the shortcut reports an error, the helper does not retry with `uiautomator` in the same check; the next ride retries. |
| A ride started by bringing Google Maps to the front on the phone | That is the one-time Layers check for this Maps process, not a projection fault. Keep the phone unlocked, let Maps return to its browse screen and start navigation; later rides in the same Maps process skip the check. Ending the ride during the check closes the Layers menu. |
| Album art does not take over the dash home | Check **Media ? On the dash ? Album art on the dash** is on (default on), something is actively playing with a title, and you are not navigating - turn prompts, calls and toasts always take priority. Some apps do not publish a media session; without cover art the theme accent and equaliser tile stand in. |
| Phone night mode changed after a ride | The helper journals your original `ui_night_mode` and restores it on End ride, when its client dies (app force-stopped or killed), when the next helper starts, and the app keeps a pending marker so the next ride also restores it if the helper was killed too. Manual fallback: Quick Settings dark-theme toggle or `adb shell cmd uimode night auto` (or `yes`/`no`). |

## Not yet included

- **Built-in offline routing fallback** (MapLibre + OSM vector tiles + Valhalla/GraphHopper with a
  motorcycle profile, curated no-two-wheeler restrictions, offline packs, Fastest/Curvy/No-expressways
  modes). This is a separate large subsystem with native routing libraries and hundreds of MB of map
  data; it is intentionally not bundled yet. Until then the offline story is: Google Maps' own
  offline maps on the phone (Maps keeps issuing turns without mobile data), the dash home screen,
  media, and call alerts — all of which work over the dash's local Wi-Fi with no internet.
