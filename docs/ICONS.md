# TailGunner Line — manoeuvre icons

The turn pill's icon is drawn by the app itself on the Canvas (`ManeuverIcons` in `DashRenderer.kt`),
not taken from a font, an icon library or Google Maps. **TailGunner Line** is a custom thin-line pack
made for this project: every glyph lives on a 48-unit grid and is drawn with one rounded stroke in
the active theme's accent colour — 5.2 px wide in the 52 px turn-card box — so the same code draws
the dash stream, the phone preview and the debug gallery, and the icons read the same on all 16
themes. The canonical kind names and the example instruction behind each one live in
`ManeuverSpec.kt`; a unit test requires every example to classify to its kind.

![TailGunner Line glyph sheet — 40 manoeuvre icons](tailgunner-line-sheet.png)

*The sheet above is rendered from the prototype geometry that `ManeuverIcons` mirrors 1:1 (all 40
kinds; Blue Hour accent on the turn-card panel).*

- **India only, right-hand drive, left-hand traffic.** There is no traffic-side setting. U-turns
  always hook to the right, roundabouts always run clockwise from the 6 o'clock entry, and an
  unnamed ramp or exit always peels off to the left. A stated side ("Take the ramp on the right",
  "Exit right onto …") switches that glyph to the right-hand variant.
- **Manoeuvres only.** The pack covers Google Maps' turn-by-turn vocabulary and deliberately has
  no regulatory or information signs — no speed-limit sign, no road-number shields.
- **Numbered side-street turns stay plain.** "Take the 2nd right onto Church Street" draws the
  ordinary right-turn arrow with no numeral badge; only roundabouts carry an exit number.
- **"Keep" and "at the fork" are a split road.** "Keep left/right …", "Bear left at the fork",
  "Take the left/right fork" and "Fork left/right" draw the fork glyph with the chosen branch
  arrowed; "Slight/Bear left/right" stays a gentle curve.

| Kind (`NavInfo.kind`) | Glyph | Google Maps instructions that map to it | K1G bookkeeping code |
|---|---|---|---|
| `straight` | straight arrow | "Head east on MG Road", "Continue straight on NH 48", "Continue to follow NH 48"; anything with no side or manoeuvre keyword | `0x09` |
| `left`, `right` | 90° rounded turn | "Turn left/right onto …", "Take the 2nd left/right onto …", "Use the left 2 lanes to turn right …" (lane hints are ignored) | `0x14` / `0x15` |
| `slight_left`, `slight_right` | gentle curve | "Slight left", "Slight right at Cross Hwy", "Bear left/right toward …", "Use any lane to turn slightly left …" | `0x18` / `0x19` |
| `sharp_left`, `sharp_right` | tight elbow, then a diagonal arrow | "Turn sharp left", "Sharp right onto Ghat Road" | `0x16` / `0x17` |
| `uturn` | right-hand hook | "Make a U-turn", "Make a u-turn onto Main Rd" | `0x1A` |
| `keep_left`, `keep_right` | split-road fork, chosen branch arrowed | "Keep left onto NH 48", "Keep right to stay on …", "Bear left at the fork", "Take the left/right fork", "Fork left/right onto …" | `0x06` / `0x05` |
| `merge`, `merge_left`, `merge_right` | joining road(s) meeting an arrowed main road | "Merge onto NH 48", "Merge onto NH 48 via the ramp", "Use the right lane to merge onto …", "Merge left/right …" | `0x04` / `0x03` / `0x04` |
| `ramp_left`, `ramp_right` | road leaving sideways on a shallow diagonal | "Take the ramp", "Take the ramp toward …", "Take the ramp on the right" | `0x28` / `0x27` |
| `exit_left`, `exit_right` | straight main road with an arrowed exit branch peeling off | "Take the exit", "Take exit 13 toward Hwy 99", "Exit right onto Service Rd", "Take the exit on the right" | `0x28` / `0x27` |
| `roundabout` | entry stem, clockwise ring, open arrowhead | "Enter the roundabout", "Go around the rotary"; no exit named, or an exit count outside 1–19 | `0x31` |
| `roundabout_exit_1` … `roundabout_exit_19` | ring with a radial exit arrow at the exit bearing; from exit 4 on, the numeral sits inside the ring | "At the roundabout, take the 2nd exit onto …", "Take the 12th exit", "At the roundabout, take exit 3". Plain directions map clockwise: left → 1, straight → 2, right → 3, U-turn → 4 | `0x32`…`0x3A` (1–9), `0x46`…`0x4F` (10–19) |
| `ferry` | boat with cabin, funnel and one wave line | "Take the ferry to the island", "Board the ferry", "Take the train ferry" | `0x09` (no ferry code verified on the dash) |
| `arrive` | destination pin with a dot | "Your destination is on the left", "You have arrived …" | `0x00` |
| `recalculating` | open ring with an arrowhead | "Recalculating…", "Rerouting…" | `0x1C` |

**How an instruction is read.** `NavParser.kind()` looks only at the manoeuvre clause: everything
from "onto"/"toward(s)" on names the road, a landmark tail ("after the signal", "at the fork",
"near …") is cut, and leading lane hints ("Use the left 2 lanes to …", "Use any lane to …",
"In 200 m, use the right lane to …") are dropped before the side is read. Arrival, recalculation,
roundabout, ferry and U-turn are recognised before the road name is cut, so "Turn right onto
Roundabout Road", "Turn left onto Ferry Road" or "Turn right onto U-Turn Street" still draw the
turn. "Merge right" merges; "Turn right to merge" is a right turn; "Keep right to merge" keeps
right. "At the roundabout, make a U-turn" is exit 4, not a plain U-turn. "Take the 2nd exit onto
Highway 48" is a roundabout even without the word roundabout, while "Take exit 13 toward Hwy 99"
is a highway exit (`exit_left` in India). Unnamed ramps and exits default to the left; an explicit
"on the right" / "Exit right" gives the right-hand glyph. A roundabout, ferry or U-turn named only
in a landmark tail ("Turn left after the roundabout", "Take the exit after the ferry") does not
override the turn, and "Fork Road" in a landmark tail is a street, not a fork.

**What is sent to the dash.** Nothing about the icon pack changes the wire protocol.
`NavInfo.glyph` mirrors the field-verified K1G glyph catalog (the table's last column) only for
tests and bookkeeping; `RideService.navFields()` still sends `GLYPH_NONE` (`0xFF`) on every route
card so the dash's own turn bubble stays hidden, and the dash's K1G control/video packets are
untouched.

**Debug gallery (debug builds only).** `DebugManeuverGallery` renders every glyph at the turn-card
proportion (52 dp box, 5.2 dp stroke) with its kind and trigger phrase, the roundabout grid
(generic + exits 1–19), seven full 526×300 turn-card samples drawn through `DashRenderer`, and every
theme's accent on its panel colour:

```
adb shell am start -n com.tailgunner450.app/.DebugManeuverGallery
```

It is registered only in the debug manifest and is absent from release APKs (manifest and dex).

<p>
  <img src="gallery-turn-card.png" width="230" alt="Debug gallery: turn-card frames">
  <img src="gallery-roundabouts.png" width="230" alt="Debug gallery: roundabout exits">
  <img src="gallery-themes.png" width="230" alt="Debug gallery: theme accents">
</p>

*Debug gallery captured on the Nothing Phone (26 Dec, when the catalogue still had seven palettes):
2× turn-card frames drawn through `DashRenderer`, the numbered roundabout tiles (ring, exit arrow
and numeral) and the seven theme accent panels of that capture. The gallery now lists all 16.*
