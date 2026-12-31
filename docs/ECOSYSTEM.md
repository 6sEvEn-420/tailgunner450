# Other Tripper Dash projects

A dated survey of community projects that put maps, media or controls on the Royal Enfield Tripper
Dash. These are independent projects, not endorsements. Features change quickly, so the notes below
are tied to the sources at the bottom and checked on **31 December 2026**.

## What is out there

| Project | Platform | How it reaches the dash | What it offers | Where it differs from TailGunner |
| --- | --- | --- | --- | --- |
| [REau](https://github.com/murkiriel/reau) | Android 10+, AGPL-3.0 | Presents itself as an Android Auto head unit inside the phone; mirrors Android Auto (Waze, Google Maps) over the dash's Wi-Fi | Screen-off lock mode; handlebar joystick profiles; Tripper Pod arrows over Bluetooth; info ring (rain, wind, UV, air, sun, battery, signal, GPS); wallpaper gallery with rotating photos, an editor for the round glass and a day/weather road, with video/GIF wallpapers in test builds; trips (test builds); 10 languages; 4–6 fps with an off-by-default experimental 8 fps | Needs Android Auto in developer mode with the head unit server running. TailGunner instead drives Google Maps itself on a hidden virtual display, adds full-bleed album-art mode, 11 offline-rendered 16 s HDR film themes, custom photo and MP4 video wallpapers with focus/zoom, 40 TailGunner Line manoeuvre icons, a loopback simulator and MIT-licensed source. TailGunner does **not** support the Tripper Pod, Android Auto mirroring, animated GIF wallpapers, or trip recording. |
| [TripperDash++](https://github.com/kolaCZek/TripperDashPlusPlus) · [site](https://tripperdash.kolaczek.cz/) | iOS 18.6+, PolyForm Noncommercial | Own iPhone app; live video stream to the round Tripper Dash | 3D heading-up OpenStreetMap map with live turn arrow and speed-linked zoom; Apple Maps turn-by-turn (Google Maps optional via paid Pro subscription, including two-wheeler routing in India); optional offline voice guidance in 12 languages; weather ahead, speed limits and camera alerts; alternatives and traffic; route planning, favourites, GPX import, saved/shared routes; trip computer and 30-day ride history; calls and Apple Music on the dash; works with the phone locked and in a pocket | iPhone-only and non-commercial licence; its own map and routing engine rather than Google Maps visuals. TailGunner is Android, MIT, free, and uses Google Maps directly. TailGunner does not yet have built-in offline routing, voice guidance, route planning, GPX tracks or ride history. |
| [Dash Nav](https://github.com/hateme-loveme-idc/dash-nav) | Android 14+ | Runs Google Maps on a hidden screen through Shizuku and streams it over the dash's Wi-Fi | Real Google Maps with next turn and ETA; music and caller information on the dash's gold band; joystick menu for media, phone screen on/off and closing the projection; idle wallpaper or clock; adaptive 4–12 fps | Closest in approach to TailGunner. The phone screen is turned off manually with the power button; Dash Nav does not turn it off by itself. TailGunner adds automatic **Ride Lock** with a configurable delay, album-art home mode, eleven film themes plus a live custom wallpaper playlist (photos, MP4 video, focus/zoom), sixteen palettes, TailGunner Line icons, a simulator and a local-first design. |
| [OpenDash](https://github.com/subtlesayak/open-dash) · [fork](https://github.com/OpenMotoDash/open-dash) | Android 10+, Apache-2.0 | Own dash UI rendered off-screen, routed with OSRM and MapLibre/OpenFreeMap, encoded as H.264 over RTP | Off-screen navigation with OSRM routing, ETA, off-route recalculation, saved destinations and Google Maps share-in; ride history and stats; garage with vehicles, service intervals, fuel diary and expenses; idle wallpaper gallery for up to five local images, GIFs or MP4s with crop/fit; media and caller cards (album art disabled until the dash packet format is verified); local SQLite, optional own Firebase sync; Material 3 UI | Uses its own OSM map and routing, not Google Maps. TailGunner keeps Google Maps visuals and guidance, adds full-bleed album art on the dash, eleven film themes, a photo/MP4 live wallpaper playlist with focus/zoom, and works without any cloud setup. OpenDash has garage, expense and ride-history features that TailGunner does not have, and supports GIF wallpapers that TailGunner does not. |
| [Cow Tripper Dash](https://github.com/evandroreis01/CowTripperDash) | Android, GPL-3.0 | Own navigation rendered to H.264/RTP over the dash's Wi-Fi | OSRM full-screen map with arrow, distance, street and ETA; automatic dash Wi-Fi connection; offline state maps (MapLibre + OpenFreeMap); speed cameras and optional risk overlay; caller name with joystick answer/end; music title, artist and cover on the dash; 12 fps | Own navigation engine instead of Google Maps; Portuguese-first. TailGunner adds Google Maps visuals, Ride Lock, album-art mode, film themes, custom live wallpapers (photos and MP4 video) and a simulator. |
| [better-dash](https://github.com/OpenMotoDash/better-dash) | Python (macOS/Linux, Raspberry Pi goal), Apache-2.0 | Python K1G/UDP emulator streaming H.264 RTP | Protocol emulator; live Python/Qt UI; GPX track follower with pre-cached OSM tiles; responds to dash joystick; Pi Zero target; Android Auto branch still exploratory | Developer/reference and Raspberry Pi project, not a phone app. TailGunner is a native Android Kotlin/Compose app with the real Google Maps hand-off. |

## What TailGunner does that is distinct

- **Google Maps with the phone screen off or asleep.** TailGunner drives Google Maps on a hidden
  `2400 × 1140` virtual display and keeps the `526 × 300` stream running through a foreground
  service. **Ride Lock** turns the phone panel off after 5–120 s, and navigation continues while the
  phone sleeps or sits in a pocket. No Royal Enfield app or Android Auto head-unit server is needed.
- **Your own live wallpapers.** Add up to eight photos (multi-select) or short muted MP4 videos in
  **Dash → Wallpaper**. Photos hold for 10/20/40/60 s with focus and zoom framing; videos play their
  full length (up to 30 s, 1080p) at ≤ 6 fps on the dash. The playlist replaces the theme backdrop in
  Full mode under the legibility scrims; motion off keeps the first entry as a still. The eleven
  factory-colour themes also ship as seamless 16.0 s HDR MP4 loops with matching lossless posters.
- **Album art mode.** When music plays and navigation is idle, the home screen becomes a full-bleed
  cover sleeve with a fitted *Title · Artist* capsule and progress.
- **A complete instrument, not only a map.** Sixteen palettes, 40 TailGunner Line manoeuvre icons,
  readable clock, media card, incoming-call pill, status and battery, with navigation, calls and
  safety states always taking priority.
- **Local-first and MIT-licensed.** No account, ads, analytics or cloud backend; the only outgoing
  request is the optional Open-Meteo temperature lookup. A loopback simulator exercises the link
  without a motorcycle.

## What TailGunner does not have yet

- Tripper Pod support, Android Auto mirroring, or an iOS app.
- Built-in offline routing and voice guidance — TailGunner relies on Google Maps, including its
  offline maps and normal Google voice guidance.
- Route planning, GPX import, trip computer, ride history, garage or expense tracking.
- Animated GIF wallpapers and per-wallpaper rotation schedules: TailGunner's library takes photos
  and MP4 video and plays them in one import-order playlist (photo hold or full video length).
- A proven multi-language UI; the interface ships in English only.

## Sources (checked 31 December 2026)

- REau — <https://github.com/murkiriel/reau>, <https://murkiriel.github.io/reau/en/>,
  <https://github.com/Murkiriel/reau/releases>
- TripperDash++ — <https://github.com/kolaCZek/TripperDashPlusPlus>,
  <https://tripperdash.kolaczek.cz/>, <https://tripperdash.kolaczek.cz/support>,
  <https://tripperdash.kolaczek.cz/changelog>
- Dash Nav — <https://github.com/hateme-loveme-idc/dash-nav>
- OpenDash — <https://github.com/subtlesayak/open-dash>, <https://github.com/OpenMotoDash/open-dash>
- Cow Tripper Dash — <https://github.com/evandroreis01/CowTripperDash>
- better-dash — <https://github.com/OpenMotoDash/better-dash>

TailGunner's own behaviour is documented in [USAGE.md](USAGE.md), [THEMES.md](THEMES.md),
[ARCHITECTURE.md](ARCHITECTURE.md) and [VERIFICATION.md](VERIFICATION.md).
