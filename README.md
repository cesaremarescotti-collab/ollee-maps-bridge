# Ollee Maps

Google Maps turn-by-turn navigation on an Ollee Watch, using Ollee Forge.

    Google Maps notification  ->  Android app  ->  BLE  ->  navmaps watch face

Two parts:

- **`watch/navmaps.js`** — the Forge watch face. Shows the next manoeuvre and
  the distance to it, and warns you before the turn.
- **`app/`** — a small Android companion. It reads the ongoing Google Maps
  navigation notification and writes the manoeuvre to the watch's Forge BLE
  service. No network permission: nothing leaves the phone except over
  Bluetooth, to your watch.

Tested on a Casio F-91W with an Ollee Watch one, firmware from the Q4 2026
update, Forge Beta 2.

## Reading the face

    R  250     turn right in 250 m
    R 1200     turn right in 1200 m
    R 12-5     turn right in 12.5 km (PM lights up for kilometres)

`L` left, `R` right, `S` straight on, `U` u-turn, `E` exit or roundabout,
`A` arrived, `?` not recognised.

The two day digits show the minutes left to the destination, up to 39 — the
first digit in that position does not carry all seven segments. `HR` means
navigating, `LAP` means the manoeuvre is close.

A dash stands in for the decimal point: `.` and `,` are almost invisible in
the digit positions on this display.

## The warnings

Timed, not fixed in distance. The face derives your speed from how fast the
distance falls between updates, so a warning lands the same number of seconds
before a turn whatever your speed.

| When | What |
| --- | --- |
| a new manoeuvre appears | one beep |
| ~30 s ahead | two beeps |
| ~9 s ahead | three seconds of beeping, backlight flashing |
| arrival | four beeps and a flash |

On foot that works out at roughly 40 m and 12 m, on a bike 150 m and 45 m,
in town 400 m and 125 m, on a motorway about 1 km and 325 m.

At motorway speed a fixed 100 m alert leaves under three seconds to react,
which is why the timing is derived rather than fixed. The backlight flash is
there for riding, where the beep is lost to wind and engine noise. Both run
while another face is on screen. Any button silences an alert.

With no speed worked out yet, the warnings fall back to 500 m and 100 m.

## The protocol

Plain text, 20 bytes per write, to the Forge BLE service:

| | UUID |
| --- | --- |
| Service | `C6FB0001-A37D-40AC-89BE-887D25E1F5B3` |
| RX (phone writes) | `C6FB0002-A37D-40AC-89BE-887D25E1F5B3` |

    N<sym>|<metres>|<minutes>     e.g.  NR|250|12
    X                             navigation ended

A field that is `-1`, missing or unreadable leaves the current value alone.
The face is useful on its own: anything that can write to that characteristic
can drive it, including nRF Connect by hand.

## Installing

The watch face: download `watch/navmaps.js` and load it in the Ollee Watch
app under Settings > Forge Apps > Load from file, then send it to a slot.

The Android app: take the APK from the latest release, or build it yourself
with `gradle assembleDebug`. GitHub Actions builds it on every push.

After installing, open the app and work down the buttons: allow notification
access, choose the watch, send a test. The app has a "How it works" screen
with the full set-up, including the Android restricted-settings block that
stops sideloaded apps from being granted notification access.

## Known limitations

- Google Maps writes its notification for a human, in the phone's language,
  and the wording changes between versions. `NavParser.kt` matches Italian
  and English phrasing. The app's diary always shows the raw notification
  text beside what it made of it, so unrecognised wording is easy to spot
  and easy to add.
- The Forge API cannot wake the display, so when the watch is resting you
  get the sound and the light, and read the distance after a button press.
- Android only: iOS does not let an app read another app's notifications.

MIT licensed. Not affiliated with Ollee Watch or Google.
