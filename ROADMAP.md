# Roadmap

TailGunner is at **v1.1.0**. This file tracks direction, not fixed dates or delivery promises.
See [`GOVERNANCE.md`](GOVERNANCE.md) for how decisions are made.

## Now — validate on the motorcycle

- Run the staged bike pass in [`docs/VERIFICATION.md`](docs/VERIFICATION.md): real `RE_*` Wi-Fi and
  K1G handshake, H.264 decode and latency on the round glass, physical stick codes, call control,
  daylight legibility, and full-ride testing with **Ride Lock** and **Album art on the dash**.
- Fix issues found on hardware, prioritizing the items under
  [Still needs the motorcycle](docs/VERIFICATION.md#still-needs-the-motorcycle).
- Benchmark the bundled 16 s MP4 film decoder (`ThemeVideoDashDecoder`) on multiple Android 14–17
  phones for memory, CPU temperature, and loop smoothness.

## Next

- **Navigation polish.** Tighten crop framing, round-visor turn pill spacing, and daylight contrast.
- **Media and album art.** Smooth cover-art transitions, better long-title handling, and refined
  playback controls.
- **Theme film delivery.** Decide between keeping the 47.74 MB `1052×600` MP4 pack bundled, shipping
  smaller `526×300` dash-native loops, or using Play Asset Delivery / optional downloads.
- **Play Store preparation.** Complete the dual-flavor split and checklist in
  [`docs/PLAY_STORE.md`](docs/PLAY_STORE.md) (dedicated upload keystore, R8 verification, store
  listing screenshots, and policy-compliant API surface for a Play build).
- **Custom live wallpapers.** Validate imported photos, 1080p MP4 loops and photo slideshows on a
  real ride for decode cost, thermal load and loop smoothness with **Animated wallpaper on the
  dash**; write the results into [`docs/VERIFICATION.md`](docs/VERIFICATION.md).
- **Easier onboarding.** Clearer Shizuku troubleshooting and first-run status checks.

## Exploring

- Improved offline behaviour beyond Google Maps offline maps and TailGunner's local home/media/calls.
- Signed GitHub Releases for riders who prefer not to build from source.
- More wallpaper sources (for example animated GIF support) if riders ask for it.

## Not planned

- Firmware modification, ECU tuning, flashing the Tripper Dash, or changing vehicle settings.
- Accounts, ads, analytics, telemetry, cloud sync, or a project backend.
- iOS support or unrelated dash hardware.
- Presenting TailGunner as an official Royal Enfield or Google product.

## How to help

Report bugs, share bike-test results, or open focused pull requests. See
[`.github/CONTRIBUTING.md`](.github/CONTRIBUTING.md) and [`GOVERNANCE.md`](GOVERNANCE.md).
