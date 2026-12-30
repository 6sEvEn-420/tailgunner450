# Roadmap

**TailGunner is at v1.1.0 — this is just the start.** More features are on the way across
navigation, media and themes. This page is a direction, not a promise: there are no dates, and the
owner decides what ships. See [`GOVERNANCE.md`](GOVERNANCE.md).

## Now — prove it on the motorcycle

- Complete the staged on-bike test plan in [`docs/VERIFICATION.md`](docs/VERIFICATION.md): real
  `RE_*` Wi-Fi and K1G handshake, H.264 decode and latency on the round glass, physical stick codes,
  call key injection, daylight legibility, and the first full ride with **Ride Lock** and **Album art
  on the dash**.
- Fix whatever the bike pass finds, starting with the items under
  [Still needs the motorcycle](docs/VERIFICATION.md#still-needs-the-motorcycle).
- Install v1.1.0 on the test phone and repeat the on-phone checks; the v1.0.0 results are
  summarised in [`docs/VERIFICATION.md`](docs/VERIFICATION.md).

## Next — coming soon

- **Navigation polish.** Keep improving the screen-off navigation path, crop and round-glass
  layout, and the turn pill / ETA chip.
- **Media and album art mode.** Refinements to the full-bleed album art home screen, cover-art
  handling and media controls.
- **More studio themes and art.** New themes and finishing work; remember every theme and all
  artwork in the repo today are placeholders and may change.
- **Easier setup and install.** Smoother first-run guidance and build/install helpers for users and
  contributors.
- **Community-requested features.** Open an issue with the problem and the ride it solves.

## Exploring

- Better offline behaviour (today the offline story is Google Maps offline maps plus TailGunner's
  home screen, media and calls; there is no built-in offline routing engine).
- How releases should be distributed beyond building from source; the current release APK is
  debug-signed for personal sideloading only and this has not been decided yet.

## Not planned

- Firmware modification, ECU tuning, flashing the Tripper Dash or changing vehicle settings.
- Accounts, ads, telemetry, cloud sync or a backend.
- Support for other dash hardware, iOS or the Play Store.
- Presenting TailGunner as an official Royal Enfield, Google or partner product.

## How to help

- Use it, read the [troubleshooting guide](docs/TROUBLESHOOTING.md), and report what broke.
- Try the bike checklist if you own a Guerrilla 450 with the round Tripper Dash.
- Send focused pull requests — [`.github/CONTRIBUTING.md`](.github/CONTRIBUTING.md) explains how.
  Write access is owner-approved only; ask first if that is what you need.
