# Real-ride validation checklist

Complete this on the motorcycle before calling a ride validated. Do not interact with the phone
while moving. Use a parked helper for screen checks and the simulator for fault injection.

## Before moving

- [ ] Blue Hour and the active palette load without a missing-resource or decode error.
- [ ] Notification access and the optional Maps Layers shortcut stay enabled; `stay_on_while_plugged_in` remains 0.
- [ ] Cold start reaches the first projected frame without repeated manual retries.
- [ ] Live 3D heading-up is still the default and the crop remains centred at 72.25% / 93%.
- [ ] Full, City and Minimal are legible on the round glass. Navigation is identical in all three.
- [ ] No text, manoeuvre, warning or call control is clipped by the glass.

## Ordinary ride (30–45 minutes)

- [ ] Record ride duration, approximate battery percentage and any thermal warning.
- [ ] Note time-to-first-frame, visible latency, freezes, encoder restarts and unexpected reconnects.
- [ ] Confirm key/frame decode acknowledgements remain healthy; no six-second watchdog loop.
- [ ] Verify turn instructions, road names, ETA and remaining distance follow Google Maps.
- [ ] Verify roundabout exits, keep-left/right, fork and numbered-side-street behaviour.
- [ ] Receive a call shortly before a turn; calls take precedence and navigation returns correctly.
- [ ] Confirm media/caller behaviour does not change native packet cadence or stream smoothness.
- [ ] Check stick zoom, recentre/compass and projection exit/resume with single taps only.

## Fault handling while parked

- [ ] Stop Maps repainting after a zoom/compass request: Updating appears, then MAP NOT UPDATING.
- [ ] Confirm stale turn/road/ETA disappears from video and the dash's native route card.
- [ ] Restore Maps: one genuinely new frame clears the warning; a reused bitmap does not.
- [ ] Disable dash Wi-Fi: held navigation is not represented as live after reconnect.
- [ ] Restore Wi-Fi: recovery is bounded and the first new keyframe shows the current safe state.
- [ ] Exit projection intentionally: no watchdog/reconnect loop; resume starts a fresh decode window.
- [ ] Remove and restore the Maps navigation notification: guidance evidence resets correctly.

## Day/night and resource checks

- [ ] Validate the existing dash `03 05` Auto/Dark behaviour and Maps phone-night restoration.
- [ ] Confirm no additional GPS, weather or light-sensor polling was introduced.
- [ ] Repeat `dumpsys meminfo` and the same one-second CPU samples as your baseline run.
- [ ] Compare PSS/bitmap allocation against the same UI and simulator workloads, not a cold process.
- [ ] Confirm no growing files, diagnostic history, location log, database or extra service remains.

## Stop conditions

Stop and fix before shipping a build if any of these occurs: stale guidance presented as live,
call precedence regression, packet/pacing change, watchdog loop, runaway memory, repeated ANR/crash,
unsafe corner clipping or a material sustained CPU/thermal regression.
