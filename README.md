# FujiNet Go SMS

A Sega Master System with a [FujiNet](https://fujinet.online/) in it, for Android
phones, tablets and TVs. Boot the FujiNet CONFIG client, browse a network host,
boot a cartridge over the network and play others online, all in one app. The
Android sibling of
[FujiNet Go SMS Desktop](https://github.com/FujiNetWIFI/fujinet-go-sms-desktop).

- **Six consoles**: the Master System and the Master System II, each NTSC or PAL,
  the Japanese Master System with its FM sound, and the Mark III with its FM Sound
  Unit. They are the desktop app's, transposed from MAME.
- **FujiNet's own firmware** runs inside the app. The cartridge talks to it the
  way the real one does.
- **No ROMs are included, and none is needed**: the console starts straight in
  FujiNet's CONFIG. A BIOS or the FM chip's instrument file of your own can be
  imported in Settings. Your cartridges are your own files, or come from a FujiNet
  host.

## The Control Pad

On the screen it is drawn like the real one. The D-pad goes eight ways as your thumb
slides round it, without lifting, and one thumb laid across **1** and **2** holds
both. PAUSE is always in reach; RESET or RAPID is there on the consoles that have
it. On a tablet two people can have a pad each.

Gamepads, TV remotes and keyboards work as well, for both players, and every
control can be mapped.

## Made for playing

- The machine keeps its own clock and is paced by the display, whatever the
  screen's rate.
- The controls are read just before each frame.
- Sound goes out on Android's low-latency path (AAudio, through Oboe).
- Pictures are drawn on the GPU, on their own thread.
- The FujiNet cartridge works beside the console, not in its way, so a slow network
  does not hold up the picture.

## Building

JDK 21, the Android SDK (compile SDK 36), the NDK version named in
`tools/fujinet/build-fujinet.sh`, `bash`, `git`, `python3`, `cmake`.
`local.properties` holds `sdk.dir`.

```bash
tools/build.sh :app:assembleDebug                      # every ABI
tools/build.sh -Pabi=arm64-v8a :app:assembleDebug      # one, faster
tools/build.sh :app:testDebugUnitTest                  # unit tests
tools/build.sh :app:connectedDebugAndroidTest          # on a device
SMS_ROMS=~/roms tools/release-play.sh                  # signed APK and AAB
```

The build fetches its own sources at fixed versions:

| What | Where it is pinned |
|---|---|
| The desktop app's emulator, session, input and cartridge | `tools/core/stage-core.sh` |
| FujiNet's cartridge protocol and CONFIG client | the same |
| FujiNet firmware, Mbed TLS | `tools/fujinet/build-fujinet.sh` |

What Android needs differently is in `tools/core/patches/`; the generated trees are
not committed. To change one, edit a copy of the staged tree and run
`tools/core/export-patches.sh`.

## Inside

| Part | Where |
|---|---|
| Picture and pacing | `app/src/main/cpp/display.cpp`, `pacer.h` |
| Sound | `app/src/main/cpp/audio_android.cpp` |
| Bridge to Kotlin | `app/src/main/cpp/jni_bridge.cpp` |
| Touch controls | `ui/ControlsView.kt`, `ui/Layout.kt`, `ui/ControllerArt.kt` |
| Opening files | `Media.kt` |
| Menus and pages | `ui/Screens.kt` |
| Help | `app/src/main/assets/help.md` |

The cartridge dials FujiNet on loopback port 11508. FujiNet's web page is on
11509.

## Licence

GPL-3.0; see [LICENSE](LICENSE), [COMPLIANCE.md](COMPLIANCE.md) and
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). "Sega", "Master
System" and "Mark III" name the machines; this project is not affiliated with or
endorsed by the owners of those names.
