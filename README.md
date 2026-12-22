# Yahu Client

A Minecraft launcher for me and my friends, with its own colorful block look, lots of small animations and built-in server hosting.

![Yahu Client](docs/screenshot.png)

## Download

Get the installer from the [latest release](https://github.com/Chrigu-san/YahuClient/releases/latest/download/YahuClient-Setup.exe)
(Windows 10/11, 64 bit). It needs no admin rights and puts Yahu Client on the desktop and in the Start menu.
The installer is not signed yet, so Windows may show "Windows protected your PC": click **More info**, then **Run anyway**.

## What it is

Yahu Client is a desktop launcher that installs and starts the official Minecraft: Java Edition. It manages several separate
instances (versions, mod loaders such as Fabric, NeoForge or Quilt, mods from Modrinth) and starts the game with the player's
own account.

- **Server hosting:** Create Paper, Vanilla or Fabric servers that run on your PC, with a console and a player list. While a
  server runs, Yahu Client opens its port on your router (UPnP) and shows the address friends can join with, so nobody has to
  set up port forwarding. The port is closed again when the server stops. Each server can get its own address like
  `chris.yahuclient.net`, so friends never have to type an IP. Servers never keep running unseen after the launcher closes
  or crashes.
- **Settings profiles:** Make profiles like PvP or Building and pick one per instance: Minecraft settings, key bindings
  and the Yahu mod's settings are then the same in every instance on that profile. The **Profiles** button in the side bar
  makes a profile from any instance, exports it to a `.yahuprofile` file and imports one from a friend.
- **HUD in the game:** The **HUD** page of the Yahu menu has FPS, CPS, ping, coordinates, direction, speed, clock, memory, server, keystrokes, armor status and potion effects as widgets. Move them with **Move widgets...** (drag; right click removes), set size, color, background and shadow for each. Also auto sprint, toggle sneak, zoom (hold **C**), freelook (hold **V**, look around without turning) and fullbright (key **B**). More widgets: combo, item counter, day counter, biome. In singleplayer the game pauses while the Yahu menu is open.
- **Hotkeys you can find:** Minecraft's *Key Binds* page has a search bar (action, mod or key: type `g` to see what is on
  G) and the switch **Only shared keys**, which lists just the keys with more than one action, grouped by key.
- **Packs in the game:** The **Packs** page of the Yahu menu (Right Shift) finds resource packs and shaders on Modrinth and installs them with one click into the instance you are playing.
- **Update button:** Moves an instance to a new Minecraft version, or just brings its mods to their newest builds, on one
  page. It shows what happens to every mod (Modrinth and CurseForge), adds newly needed ones and turns off those without a
  fitting build. A new version goes into a copy by default, so the old instance and its worlds stay as they are, and
  nothing is changed before every file is downloaded.
- **Library:** Search by name, group, version or mod loader (**Ctrl+F**), sort by last played, playtime or name, and start any
  instance with the Play button right on its card.
- **Fluid Glass look:** A dark, Lunar-like window with floating glass panes and violet highlights, sharp on 4K, with its
  own title bar (just minimize and close). *Black* is the other choice under *Settings > General > Theme*.
- **New instance on one page:** Name, version, mod loader (Fabric, Quilt, Forge, NeoForge or none), Yahu mods and the
  settings profile. Search any mod (Modrinth and CurseForge together, only what fits the version and loader) and add it
  with one click; dependencies come along and everything is downloaded before the page closes. A modpack file can be
  imported from the same page; "More options" opens the full dialog. Java is always picked and downloaded automatically.
- **In-game Yahu menu:** In Fabric instances for Minecraft 26.3 (with Fabric API), the launcher adds the small Yahu mod.
  It turns Minecraft's menus into dark steel: slabs with two cut corners, heavy capitals and violet accents over the 1.18
  panorama in black and white, with the main menu as a column on the left. In winter it snows in every menu, snow lies on
  the buttons, and Christmas lights hang along the top (from December 1 to January 6; all of it can be switched off). The
  Yahu Mods button (title screen and pause menu) or Right Shift opens the Yahu menu, a full-screen console with every mod
  on the left and its settings on the right: a pixel-exact PvP crosshair, karaoke lyrics in the sky for
  the song you play in Spotify or your browser (line by line, word by word or kinetic; mountains stand in front of them), and custom skies (a black hole, a
  real-looking day, golden hour, aurora, nebula, or a picture of your own), plus a hotbar and inventory look (every container; stack numbers stay in Minecraft's own font) in several
  styles.
- **Sign-in:** Players sign in through the official Microsoft login page in their browser. The launcher receives a token
  only to verify game ownership and start Minecraft. Passwords never pass through the launcher.
- **No cheats, no server tricks:** The launcher starts the official game; the Yahu mod only draws things for the player
  (crosshair, lyrics, its menu). It doesn't change network traffic or what the game sends to servers.
- **No data collection:** No telemetry and no accounts of its own. Everything stays on the player's PC
  (`%APPDATA%\YahuClient`). The only Yahu service is the address service for server names: it stores the name, its
  current IP and port, nothing else. The lyrics mod, while it is on, asks [LRCLIB](https://lrclib.net) for the lyrics of
  the playing song (title, artist, album and length); no lyrics are stored in Yahu Client itself.
- **Downloads** come only from official sources (Mojang/Microsoft, Modrinth, mod loader projects) and are checked against their hashes.
  Server software is downloaded straight from Mojang, PaperMC and Fabric.

## Based on Prism Launcher

Yahu Client is a fork of the open-source launcher [Prism Launcher](https://github.com/PrismLauncher/PrismLauncher)
(itself based on PolyMC and MultiMC). The game logic comes from there; Yahu Client adds its own interface, theme, icons,
single-window navigation and server hosting. Big thanks to the Prism Launcher, PolyMC and MultiMC contributors.

## Building and contributing

Windows build instructions, tests, Microsoft login setup and the release steps are in [YAHU.md](YAHU.md).
`main` is protected: every change goes through a pull request.

## License

GPL-3.0, like Prism Launcher. See [LICENSE](LICENSE) and [COPYING.md](COPYING.md).
Fonts are licensed under the SIL Open Font License (`launcher/resources/yahu/fonts`).

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.
