# Contributing

TailGunner is a personal, unofficial companion app for a Royal Enfield Guerrilla 450 with the round
Tripper Dash. Bug reports and focused pull requests are welcome; there is no support SLA. By
participating you agree to the [`CODE_OF_CONDUCT.md`](CODE_OF_CONDUCT.md).

## Before you open a PR

1. Read [`README.md`](README.md), [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md),
   [`NOTICE.md`](NOTICE.md) and [`AGENTS.md`](AGENTS.md).
2. Open an issue first for anything larger than a small fix, so the scope is agreed before you spend
   time on it.
3. Do not commit build outputs, APKs, signing keys, `local.properties`, device serials, private IP
   addresses, debug tokens, ride logs, notifications or any other personal data.
4. Do not add official Royal Enfield imagery, logos, fonts or other third-party brand artwork. See
   [`NOTICE.md`](NOTICE.md) for what is original and what stays private.
5. Keep changes focused. Match the existing Kotlin/Compose style and avoid unrelated reformatting.
6. Run the checks locally (JDK 17+; developed with JDK 21, Android SDK 36):

   ```powershell
   .\gradlew.bat testDebugUnitTest lintDebug assembleDebug --console=plain
   ```

   CI runs the same checks on Ubuntu. `assembleRelease` is worth running for release-affecting changes;
   the release APK is intentionally unminified and debug-signed for personal sideloading. For UI,
   theme, icon or typography work, inspect the rendered sheets in `app/build/theme-sheet/`.

7. Update the right document (README stays a front door), and add a `CHANGELOG.md` entry for
   user-facing changes. Use the pull-request template.

## Behaviour that must not regress

- **Firmware safety:** only standard read-only K1G control and video packets; no firmware flashing,
  ECU or vehicle-setting writes; no arbitrary shell-command binder method. Unknown dash packets are
  ignored, never echoed.
- **Pacing and geometry:** ≤ 6 fps, ≥ 2 ms between datagrams, keyframe quiet gap; 526×300 stream inside
  the 263 px round visor; nav, calls and safety states keep precedence over home content.
- **Tests covering those rules:** `StickPolicyTest`, `K1gTest`, `DashMessagesTest`, `VideoRtpTest`,
  `TxPacingTest`, `RtpSenderTest`, `ProjectionGeometryTest`, `CallPolicyTest`, `ThemesTest` and the
  render tests.
- **Local-first:** the app remains local-only — no accounts, telemetry, cloud services or new external
  requests beyond the documented Open-Meteo weather call.
- **Honest docs:** no invented stats, ratings or on-bike claims. Say what was verified on a phone or
  simulator and what still needs the motorcycle.

## Development setup

See [`docs/SETUP.md`](docs/SETUP.md). For a quick orientation to the code and invariants, read
[`AGENTS.md`](AGENTS.md).

By contributing you agree that your code and original documentation/artwork contribution is licensed
under the repository's [MIT licence](LICENSE).
