# Stock Tripper app and TailGunner

A dated, sourced record of how TailGunner compares with the official Royal Enfield app for
navigation on a Tripper Dash. Official apps change and model rollouts differ, so **the claims below
are tied to the sources listed at the bottom, checked on 30 December 2026**. Re-check before citing
this page in a post or review.

Community projects are covered separately in [ECOSYSTEM.md](ECOSYSTEM.md).

## Short version

- **TailGunner does not use or need the Royal Enfield app.** It drives Google Maps itself on a hidden
  virtual display and projects the result to the dash over the bike's Wi-Fi. The Royal Enfield app
  can stay closed.
- **Royal Enfield's own FAQ says the RE app is still required for navigation projection:**
  *"the RE app is still required when you want to project turn-by-turn or Full Map navigation onto
  the TFT display"*. The same FAQ says music and calls work over Bluetooth without the app.
- **TailGunner streams with the phone panel off.** Once a ride is live, the **Ride Lock** setting
  turns the phone's display off after a chosen delay (5–120 s) while the foreground service keeps
  streaming; the power button wakes the phone for a while and the timer re-arms. The phone can also
  sleep normally without Ride Lock.
- **The stock app's screen-off story is changing.** For years owners reported that navigation only
  worked with the phone screen on and the RE app open in front. In March 2026, an RE app update
  added locked-screen navigation on Android (and "persistent navigation" that resumes after an
  interruption or close); availability has been rolling out unevenly by model, according to owners
  in July 2026.
- **Both need a running app and a powered phone.** TailGunner must stay running as a foreground
  service with Shizuku's hidden display alive; the phone must be switched on and connected to the
  dash Wi-Fi. "Phone switched off" stops any navigation, official or not.

## Side by side

| | Royal Enfield app (as documented, Dec 2026) | TailGunner 1.1.0 |
| --- | --- | --- |
| App that must be running for navigation | Royal Enfield app (per RE's FAQ) | TailGunner (foreground service + Shizuku); the RE app is not used |
| Display off during navigation | Locked-screen navigation added to the Android app in March 2026; owners report the rollout varies by bike | **Ride Lock** switches the phone panel off while streaming; verified on the test phone, the moving-ride check is on the bike list |
| Map source | Royal Enfield app, Google Maps-powered | Google Maps two-wheeler navigation on a hidden virtual display |
| Phone must be powered on and connected | Yes | Yes |
| Album art on the dash | Not covered by this comparison | Yes — full-bleed album art home mode when media plays (toggle in Media → On the dash) |

## What we can and cannot say

- **Say:** "Maps with the phone panel off." "No need to keep the Royal Enfield app open."
  "TailGunner drives Google Maps itself."
- **Do not say:** "works with the phone switched off", "works when the app is force-stopped", or
  "the official app can't do screen-off navigation". The first two are false for any app; the third
  ignores the March 2026 update and its uneven rollout.
- The full moving-ride check with the real dash is still on the
  [motorcycle list](VERIFICATION.md#still-needs-the-motorcycle); say "verified on the phone" until
  that pass is done.

## Sources (checked 30 December 2026)

- Royal Enfield, *Tripper Dash 2.0 — Navigation, Music, Calls and Location Sharing* (FAQ: RE app
  required for navigation projection; navigation works only while the phone is on and connected;
  older Tripper Dash requires the RE app in the background). <https://www.royalenfield.com/in/en/tripper-dash>
- Royal Enfield, *Royal Enfield App — Connect, Navigate & Shop Accessories Online* (navigation only
  available when connected to Tripper / Tripper Dash; after a map crash, reopen navigation and start
  again). <https://www.royalenfield.com/in/en/re-app>
- CarandBike, *Royal Enfield App Updated: Navigation Now Works With Phone Screen Locked* (27 March
  2026; Android locked-screen navigation, persistent navigation, iOS later). <https://www.carandbike.com/news/royal-enfield-app-updated-navigation-now-works-with-phone-screen-locked-3219935>
- Rushlane, *Royal Enfield Himalayan 450 Tripper Dash Review Post Feb 21st FOTA Update* (29 February
  2024; phone screen stays on during navigation, battery drain). <https://www.rushlane.com/royal-enfield-himalayan-450-tripper-dash-review-post-feb-21st-fota-update-12489262.html>
- r/royalenfield, *Did anyone get the locked-screen Tripper navigation update on Guerrilla 450?*
  (18 July 2026; owners report the rollout varies by model). <https://www.reddit.com/r/royalenfield/comments/1uzeo4p/did_anyone_get_the_lockedscreen_tripper/>
- Google Play review of the Royal Enfield app: *"The app needs to be in focus and the phone screen
  on in order to display on the Tripper dash."* <https://play.google.com/store/apps/details?id=com.rena.royalenfield.reprime>

TailGunner's own behaviour on this page is documented in [USAGE.md](USAGE.md),
[VERIFICATION.md](VERIFICATION.md) and [ARCHITECTURE.md](ARCHITECTURE.md).
