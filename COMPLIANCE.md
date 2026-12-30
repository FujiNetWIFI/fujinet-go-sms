# Licensing and compliance

| Component | Licence | How it enters the build |
|---|---|---|
| This app | GPL-3.0-or-later | this repository |
| FujiNet Go SMS Desktop's core (session, input, cartridge) | GPL-3.0-or-later | fetched at a fixed version by `tools/core/stage-core.sh` |
| The console, transposed to C from MAME's Master System, VDP and PSG | BSD-3-Clause | part of the desktop's core, notices kept in each file |
| ymfm (the YM2413) | BSD-3-Clause; © Aaron Giles | part of the desktop's core, unchanged |
| z80.h | zlib; © Andre Weissflog | part of the desktop's core |
| FujiNet firmware, and its Master System cartridge and CONFIG client | GPL-3.0-or-later | the cartridge's sources are staged by `tools/core/stage-core.sh`; `libfujinet.so` is built by `tools/fujinet/build-fujinet.sh` |
| Mbed TLS | Apache-2.0 or GPL-2.0-or-later | built with the firmware |
| Oboe, AndroidX, Jetpack Compose, Kotlin | Apache-2.0 | Gradle |

The combined work is distributed under **GPL-3.0**. This repository, with the
sources its scripts fetch, is the corresponding source.

## Changes to other people's code

- The desktop core: `tools/core/patches/`, one file for each purpose.
- FujiNet firmware: `tools/fujinet/build-fujinet.sh` and `tools/fujinet/patches/`
  hold every change (a shared library, an entry point the app calls, Android's
  paths, Mbed TLS, and booting `.sg` cartridges).

## ROMs

Sega's BIOSes and cartridges and the YM2413's instrument ROM are copyrighted. None is
in the app or in this repository. No console needs one: a user can import their own
on the device, and the only Master System program in the app is FujiNet's own CONFIG
client. The app does not say where to find a BIOS, and no game is fetched unless the user asks FujiNet for it.

`tools/release-play.sh` looks for those images in every file of a release before
it passes.
