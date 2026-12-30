# Stick controls — nine design directions

> **Chosen: 01 Liquid Glass.** It now ships in the production Media tab
> (`app/src/main/java/com/tailgunner450/app/StickControls.kt`). The concept-only test
> composables and render harness were retired after porting, per the no-dead-code rule; this
> folder keeps every rendered direction as the design archive.

Design exploration for the Media tab's **Stick controls** card. Each direction turns the old
five-section, 18-row table into a four-mode card: **Map · Media · Volume · Calls**. Only the
selected screen's gestures are shown, hints move into one quiet footnote, and every mode control
is a real clickable Compose tab.

The production winner is verified by `app/src/test/java/com/tailgunner450/app/StickControlsUiTest.kt`.

## Files

| File | What it is |
| --- | --- |
| `index.html` | Visual gallery with notes, shortlist and every sheet (open in a browser) |
| `overview-all.png` | 3×3 contact sheet of all nine directions, Map mode |
| `overview-01-04.png` / `overview-05-08.png` | 2×2 overviews at larger scale |
| `01-glass.png` … `09-blueprint.png` | Pair sheet: Map + Media for each direction |
| `01-glass-modes.png` … `09-blueprint-modes.png` | All four modes for each direction |

Copies of every render also stay in `app/build/theme-sheet/stick-*.png`.

## The nine directions

| # | Name | Direction |
| --- | --- | --- |
| 01 | **Liquid Glass** | Native Blue Hour glass: mode rail, nested glass stage, gesture badges |
| 02 | **Machined Stick** | Lit 3D joystick with socket LEDs and spatial callouts around the hardware |
| 03 | **Werkstatt** | Braun / Nordic matte sheet, signal orange, top-view orthographic plot |
| 04 | **Field Stick** | Teenage Engineering pocket instrument: moulded colour keys, LCD, D-pad |
| 05 | **Owner's Handbook** | 1970s cream paper, serif copy, red-orange ink, engraved medallion |
| 06 | **Amber Terminal** | 1980s monochrome CRT, scanlines, dot-matrix joystick, monospace schedule |
| 07 | **Night Flight** | Avionics MFD: phosphor reticle, heading tape, bezel soft keys |
| 08 | **Field Guide** | Dark editorial spread, oversized serif mode headline, gilded rose |
| 09 | **Blueprint** | Cobalt drafting sheet, orthographic schematic, signal-yellow axes |

Shortlist from the gallery: **01** to ship natively, **02 / 04** for a signature hardware moment,
**03 / 05** to break the dark UI, **07 / 09** to stay dark and go technical.

## Regeneration (design archive)

The concept-only test composables were deleted after 01 was ported, so the sheets here are the
archive of all nine directions in every mode. Production renders live in
`app/build/theme-sheet/stick-controls-*.png` from `StickControlsUiTest`.
