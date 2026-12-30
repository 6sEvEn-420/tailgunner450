# Security and privacy

TailGunner is a local-only personal app. It has no accounts, telemetry or cloud backend, but it uses
powerful local Android capabilities: a Shizuku shell helper, a notification listener, an optional
accessibility service scoped to Google Maps only, and optional call permissions. See
[`docs/PRIVACY.md`](../docs/PRIVACY.md) for the data-flow summary.

## Supported versions

| Version | Supported |
|---|---|
| 1.1.x | Yes (current) |
| 1.0.x and older | No — please retest on 1.1.x before reporting |

Only the latest `main` branch and current release receive fixes.

## Reporting

Please report security or privacy issues **privately** through GitHub's **Report a vulnerability**
(Security → Advisories → Report a vulnerability) on the repository rather than opening a public issue.
Include the app version, Android version, ROM, build type (debug or release), a description of the
impact and reproduction steps. Redact tokens, serials, addresses and personal data.

Please give the maintainer a reasonable chance to fix the issue before any public disclosure. This is
a volunteer project with no bug bounty.

## Please never post publicly

- debug tokens, `adb` logs with device serial numbers, or signing material;
- real home/work addresses, live ride traces, coordinates, caller names, phone numbers or
  notification contents;
- Wi-Fi credentials or dash identifiers beyond the factory defaults already documented in the code;
- screenshots showing personal information. Redact or use the built-in simulator instead.

## Scope

The app drives Google Maps on a hidden virtual display and uses Shizuku for shell-level helpers.
Reports about bypassing Android permissions, escaping the intended local-only design, leaking
ride/location/notification data, or exposing the privileged helper beyond its fixed binder interface
are in scope. Issues in third-party apps (Google Maps, Shizuku, Spotify, etc.) belong with their
respective maintainers. Missing features and known limits listed in `../docs/TROUBLESHOOTING.md` are not
security issues.
