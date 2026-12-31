# Contributing

TailGunner is an open-source, unofficial companion app for a Royal Enfield Guerrilla 450 with the
round Tripper Dash. Anyone is welcome to report bugs, improve docs, design, tests or code, and send
focused pull requests. You do **not** need write access to contribute. By participating you agree to
the [`CODE_OF_CONDUCT.md`](CODE_OF_CONDUCT.md).

## Start here

1. Read [`../README.md`](../README.md) for what the app is, and [`../docs/README.md`](../docs/README.md)
   for the guide index.
2. For code or theme changes, read [`../docs/ARCHITECTURE.md`](../docs/ARCHITECTURE.md) and
   [`../NOTICE.md`](../NOTICE.md).
3. Check [`../ROADMAP.md`](../ROADMAP.md) for what is next. Small fixes can go straight to a pull
   request; open an issue first for anything larger so scope is agreed before you spend time on it.
4. Read [`../GOVERNANCE.md`](../GOVERNANCE.md) for roles, reviews and access.

## Ways to help

- **Use it on a bike.** The bike-only checks in [`../docs/VERIFICATION.md`](../docs/VERIFICATION.md)
  are the most valuable reports right now; say what was tested and what was not.
- **Report bugs** with the issue form (version, phone, Android version, simulator or real ride).
- **Improve docs or design.** Fix unclear steps, add a render sheet, help finish the placeholder
  themes and artwork.
- **Send code.** Every behaviour change needs a focused test or a clear explanation in the PR of why
  not.
- **Triage.** Reproduce issues, ask for missing details, or suggest a good first issue.

## Development setup

You need JDK 17+ (developed with JDK 21) and Android SDK platform 36. Windows users with a phone
attached can build and install in one step:

```powershell
.\scripts\install.ps1
```

Or run Gradle directly (macOS/Linux: `./gradlew`):

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug --console=plain
```

CI runs `testDebugUnitTest lintDebug assembleDebug` on Ubuntu. For release-affecting changes also run
`assembleRelease`; the release APK is intentionally unminified and debug-signed for personal
sideloading. For UI, theme, icon or typography work, inspect the rendered sheets in
`app/build/theme-sheet/`. Tests run on the JVM with Robolectric; no phone is needed. A single test can
be run with `--tests "com.tailgunner450.app.ThemeRenderTest"`.

## Repository layout

| Path | What lives there |
| --- | --- |
| `app/` | Android app: Kotlin/Compose source, AIDL, resources, baked theme art, debug tools and tests |
| `docs/` | All guides; [`docs/README.md`](../docs/README.md) is the index |
| `design/` | Original art sources: Chrome Monolith icon masters, PC-HDR theme video pipeline (`theme-videos/`), brand art (`brand/`) |
| `assets/` | Shipped repository images: banner, social preview, architecture plate, real screenshots |
| `scripts/` | Install helpers (`install.ps1`, `install.sh`) for building and sideloading |
| `.github/` | CI, issue forms, PR template, Dependabot, CODEOWNERS and these community files |
| Root | `README`, `CHANGELOG`, `ROADMAP`, `GOVERNANCE`, `CONTRIBUTORS`, `NOTICE`, `LICENSE` |

## Rules for changes

- **Focused diffs.** Match the existing Kotlin/Compose style; no unrelated reformatting or drive-by
  refactors.
- **Never commit** build outputs, APKs, signing keys, `local.properties`, device serials, private IP
  addresses, debug tokens, ride logs, notifications or other personal data.
- **No official Royal Enfield imagery**, logos, fonts or other third-party brand artwork. Themes and
  all artwork are placeholders that may change; new art must be original or properly licensed. See
  [`../NOTICE.md`](../NOTICE.md).
- **Keep claims honest.** No invented stats, ratings or on-bike claims. Say what was verified on a
  phone or the simulator and what still needs the motorcycle. For comparisons with the stock app,
  follow [`../docs/COMPARISON.md`](../docs/COMPARISON.md).
- **Update the right doc** (the README stays a front door) and add a `CHANGELOG.md` entry for
  user-facing changes.

## Behaviour that must not regress

- **Firmware safety:** only standard read-only K1G control and video packets; no firmware flashing,
  ECU or vehicle-setting writes; no arbitrary shell-command binder method. Unknown dash packets are
  ignored, never echoed.
- **Pacing and geometry:** at most 6 fps, at least 2 ms between datagrams, a quiet gap after keyframe
  bursts; a 526×300 stream inside the 263 px round visor; navigation, calls and safety states keep
  precedence over home content, **including the album-art home mode**.
- **Screen-off streaming:** Ride Lock and normal screen sleep must keep the stream running; do not add
  wake locks or foreground work that breaks the thermal ladder or Ride Lock's power-button timer.
- **Tests covering those rules:** `StickPolicyTest`, `K1gTest`, `DashMessagesTest`, `VideoRtpTest`,
  `TxPacingTest`, `RtpSenderTest`, `ProjectionGeometryTest`, `CallPolicyTest`, `ThemesTest`,
  `ThemeVideoTest`, `NowPlayingTest`, `AlbumArtTest` and the render tests.
- **Local-first:** no accounts, telemetry, cloud services or new external requests beyond the
  documented Open-Meteo weather call.
- **Package & bike naming:** production code lives in `com.tailgunner450.app`; display name is
  **TailGunner**; the motorcycle model is *Royal Enfield Guerrilla 450* / *Guerrilla 450*. Do not
  reintroduce the legacy pre-rename app name outside historical changelog notes.
- **Theme media pipeline:** edit `design/theme-videos/build_videos.py` and re-run
  `render_videos.py` rather than hand-editing baked MP4 or PNG outputs.
- **Icon pipeline:** edit the Chrome Monolith masters in `design/icon/` and run `python design/icon/build_icons.py`.

## Pull requests and access

1. Fork the repository, create a branch in your fork and make the change there.
2. Run the checks, then open a pull request against `main` using the template.
3. The owner reviews every pull request (see `.github/CODEOWNERS`) and is the only person who merges.
   Address review comments in the same branch.
4. **Write access is not automatic.** If you want to become a collaborator, open an **Access request**
   issue or contact [@6sEvEn-420](https://github.com/6sEvEn-420) after you have a record of useful
   contributions. The owner decides personally; nobody should add collaborators or grant access on
   their own. See [`../GOVERNANCE.md`](../GOVERNANCE.md).

By contributing you agree that your code, documentation, design and original artwork contributions
are licensed under the repository's [MIT licence](../LICENSE).
