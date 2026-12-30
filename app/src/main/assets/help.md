# Getting started

FujiNet Go SMS is a Sega Master System with a FujiNet cartridge in its slot. The FujiNet runs inside the app, so CONFIG comes up at once and can boot games from the network. The console needs no BIOS.

1. **Pick a game in CONFIG.** Choose a host (the SD folder or a server on the network) and a game on it. FujiNet sends it to the cartridge and it starts. See [FujiNet](#fujinet).
2. **Or open a cartridge of your own.** **Cartridges** in the menu takes a `.sms`, `.sg`, `.bin` or `.rom` image, or a `.zip` of one. See [Cartridges](#cartridges).
3. **Play.** Use the Control Pad on the screen, a gamepad or a keyboard. See [Controllers and keys](#controllers-and-keys).

## This Help

The box at the top finds every section that has all the words you type. The **?** on a page opens the topic for that page.

# The screen

The picture is at the top with the controls under it. Hold the device sideways and they move to both sides of the picture. The menu is the button with three lines; on a TV, or with a gamepad, press **Back**.

The bar over the picture has the status, and buttons for the on-screen controls, cartridges, FujiNet's configuration page and Reset to CONFIG. The dot is lit while the cartridge is connected to FujiNet, and the text names the cartridge or FujiNet's state.

Messages (a cartridge opened, a gamepad connected) show for a few seconds over the picture.

## Reset

- **Reset to CONFIG** turns the console off and on: it ejects the cartridge and boots CONFIG. It is the way out of a game.
- **Soft reset** starts an opened cartridge over. After a game that came from FujiNet, it goes back to CONFIG.
- **RESET** on the first Master System is a button that the game itself reads. The Japanese one has **RAPID** in its place, and the others have neither.

## Behind other apps

The console and FujiNet keep running while you use another app, so a network game stays connected. A notification shows they are running. They are silent there unless **Sound behind other apps** is on in [Settings](#settings). **Shut down**, in the menu and in the notification, stops everything.

## On a TV

Many TVs have no file picker. There are two other ways to bring in a cartridge or a BIOS:

- **From a file manager app**: choose the file and open it with, or share it to, FujiNet Go SMS.
- **From a computer**: copy the files to the TV's folder `Android/data/online.fujinet.go.sms/files`, for example with `adb push`, then choose **Open a file…** in the app, or **Import cartridge to SD** for CONFIG to boot them. It takes them in and empties the folder.

CONFIG boots games from the network without any of this.

# Controllers and keys

The Master System has two Control Pads, each a D-pad and two buttons, **1** and **2**, and a **PAUSE** button on the console itself. Many games start with button 1.

What is held lights up in red, whoever holds it, so the screen also shows what a gamepad or a keyboard does.

## The Control Pad on the screen

- **The D-pad** goes eight ways. Slide round it without lifting your thumb.
- **1 and 2** can be held with one thumb: lay it across the middle and both go down. Roll it to one side to let go of the other.
- **PAUSE** is the console's button, and **RESET** or **RAPID** beside it where the console has one.
- **P1** is the player that the screen plays; touch it for Player 2. On a tablet a third touch puts both pads on the screen, for two people.

**Touch controls** in the menu hides everything but the picture. **Swap sides** in Settings puts the D-pad under the right thumb.

## Gamepads

USB and Bluetooth gamepads are picked up as they are connected. The first plays Player 1 and the next Player 2; or choose a player for each in **Controllers and keys**, which is remembered.

| Gamepad | Does |
|---|---|
| D-pad, left stick | the D-pad |
| A | button 1 |
| B | button 2 |
| Start | Pause |
| Select | Reset or Rapid |
| Guide | the menu |

**Left stick drives the D-pad** can be switched off, for a stick that drifts. **Back**, on the device or on a pad that has one, opens the menu.

## TV remote

The arrows are Player 1's D-pad and **OK** is button 1. **Play/Pause** is Pause, and **Rewind** and **Fast forward** are button 2, if the remote has them. **Back** opens the menu, which has a **Pause button** too.

## Keyboard

| Does | Player 1 | Player 2 |
|---|---|---|
| D-pad | the arrow keys | <kbd>I</kbd> <kbd>K</kbd> <kbd>J</kbd> <kbd>L</kbd> |
| Button 1 | <kbd>Z</kbd> | <kbd>N</kbd> |
| Button 2 | <kbd>X</kbd> | <kbd>M</kbd> |

| Console | Key |
|---|---|
| Pause | <kbd>Enter</kbd> |
| Reset or Rapid | <kbd>Backspace</kbd> |
| Soft reset | <kbd>F3</kbd> |

The app keeps <kbd>F9</kbd> (touch controls), <kbd>F11</kbd> (full screen), <kbd>Ctrl+O</kbd> (open a file), <kbd>Ctrl+R</kbd> (Reset to CONFIG), <kbd>Ctrl+,</kbd> (Settings) and <kbd>Ctrl+Shift+H</kbd> (Help).

## Map

Under **Map**, pick a control and press the key or the gamepad button it should have. A key or a button does one thing: giving it a new job takes it from the old one. The bin takes both off a control, and **Defaults** puts everything back. **Show bindings on the controls** writes them on the screen's Control Pad.

# Cartridges

The cartridge in the slot is always the FujiNet one: a game is loaded into it, from CONFIG or from a file.

## Open a cartridge

**Cartridges** in the menu, then **Open a file…**, runs the file. The app keeps a copy, listed under **Opened before**; the bin removes it. The cartridge starts again next time; **Eject cartridge** or **Reset to CONFIG** forgets it.

A cartridge can be up to 1 MB. The FujiNet cartridge works out the mapper by itself, and refuses with the reason what it cannot run. For one that it gets wrong, zip the image with a `.cfg` file that has a line such as `mapper=codemasters`.

## Import a cartridge to SD

**Import cartridge to SD** copies a cartridge into FujiNet's SD folder, so CONFIG can list it and boot it.

# FujiNet

The FujiNet is FujiNet's own firmware, running inside the app, and the cartridge in the slot is its connection to the console.

## CONFIG

CONFIG is FujiNet's program for choosing what to run:

- **Hosts** are where games come from: the SD folder, and servers on the network.
- Pick a host and a game on it. FujiNet sends the image to the cartridge, which starts it, and a FujiNet game can keep talking to the network.
- **Reset to CONFIG** brings CONFIG back.

## Configuration

**Configuration** opens FujiNet's own settings page: hosts, files and the rest. Only this device can reach it. **Restart FujiNet** starts FujiNet again under a running console.

## The console log

**Console log** shows what FujiNet prints, following the end while you are at the bottom. **Copy** puts it on the clipboard.

## An external FujiNet

**External FujiNet** in Settings skips the built-in one and connects to another FujiNet at the address you give, for example `192.168.1.20:11508`. Leave it empty for `127.0.0.1:11508`. That FujiNet must be listening there (its `[BOIP]` port). Use its own page and log.

# Settings

## The console

- **Master System**: the first one, with a Reset button.
- **Master System II**: the later model, with a newer video chip and no Reset button.
- **PAL** ones run at 50 frames a second, for games made for Europe.
- **Master System (Japan)** has FM sound built in, and the Rapid button.
- **Mark III**: its Japanese predecessor. **FM Sound Unit** is its FM add-on, and **FM mutes the PSG** plays only the FM while a game has it on.

A change restarts the console. Only games written for it use the FM sound.

## BIOS and FM files

No console needs these. They are copyrighted, so none comes with the app, but you can import your own: a file, several, or a zip that holds them, such as MAME's `sms.zip`. A file is known by what is in it, whatever it is called.

- **A BIOS** is a console's own start-up screen; some have a game built in. It plays its part and hands over to CONFIG or the cartridge. **BIOS** in Settings chooses one for each console.
- **The FM instrument file** (`ym2413_instruments.bin`) is the FM chip's own table of sounds. Without it the app uses a very close one.

## Picture

- **TV aspect**: wide pixels, as a television showed them, or square ones.
- **Smooth scaling** blends the pixels when the picture is stretched; off leaves them sharp.
- **Full screen** hides the system's bars.

## Sound

- **Volume** is the console's own, under the device's.
- **Sound behind other apps** keeps it audible while you use something else.

# Troubleshooting

- **FujiNet is not connected**: it is still starting, or the external address is wrong. The cartridge tries again at the next request.
- **A game does nothing after its title**: press button 1. Some want **PAUSE**.
- **A game runs too fast or its picture is cut**: it was made for a PAL console. Choose one in [Settings](#settings).
- **The D-pad moves by itself**: a gamepad's stick drifts. Switch off **Left stick drives the D-pad** in [Controllers and keys](#controllers-and-keys).
- **A gamepad does nothing**: it may be the other player's, or its buttons may be given other jobs. See [Gamepads](#gamepads).
- **No sound**: check both volumes. Another app may have the sound: leave this one and come back.
- **It stops in the background**: some devices stop apps to save power. Allow this one to run in the background in the device's battery settings.

# About and licences

FujiNet Go SMS is free software under the GNU General Public License, version 3 or later. Copyright © 2026 Thomas Cherryhomes.

- **The console** comes from MAME's Master System, its VDP and its sound chip (BSD-3-Clause), and **ymfm** (BSD-3-Clause), by Aaron Giles, makes the FM sound.
- **The FujiNet firmware** (GPL-3.0-or-later) runs inside the app, and the cartridge's own sources are the firmware's.
- **Oboe** (Apache-2.0) plays the sound. **Mbed TLS** (Apache-2.0 or GPL-2.0-or-later) secures FujiNet's connections.
- No copyrighted ROM is part of the app.

FujiNet Go SMS is not made or endorsed by Sega.

[fujinet.online](https://fujinet.online/) · [Report an issue](https://github.com/FujiNetWIFI/fujinet-go-sms/issues)
