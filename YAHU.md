# Yahu Client

Yahu Client is a Minecraft launcher based on [Prism Launcher](https://github.com/PrismLauncher/PrismLauncher), with its own design.
Under the hood it is still Prism, so every Prism feature works the same way: instances, mod loaders, Modrinth, Java management, import and export, and more.

## What's different from Prism

- **Black glass look** (since the redesign; replaces the block look below, same API): `YahuStyle::rounded()` is now a smooth rounded rectangle and `blockEdges()` draws a glass rim (bright at the top, fading down) with a sheen under the top edge, so every widget that used the block edges became glass. `blockColor()` returns the single accent for every entry (Lunar style, no rainbow). The new default palette *Glass* is near-black with a violet accent; `YahuBackdrop` paints a few soft lights in the dark at the screen's real resolution (`devicePixelRatioF()`, so it stays crisp on 4K), the sidebar is translucent, and the home banner (`YahuHero::paintLandscape`) is a black-glass pane with drifting lights and fine stars instead of the pixel landscape. The display and pixel fonts now fall back to Instrument Sans (smooth, no pixel font). The old paragraph below still describes the block shapes that existed before and the stylesheet in `YahuTheme.cpp`.
- **Fluid Glass** (default palette `fluid`, switch to *Black* under *Settings > General > Theme*): `YahuStyle::paintGlass()` draws the desktop wallpaper exactly behind a widget (read with `SPI_GETDESKWALLPAPER`, "Fill" assumed), blurred (three box passes on a 1/10 copy, then smoothly scaled to the screen's full pixel size, so it is crisp on 4K), with macOS-like vibrancy (more saturation), a darkening `depth`, a violet-to-blue sheen laid out in screen space (title bar, rail and pages flow into each other) and a faint grain against banding. Backdrop, title bar and sheets paint it and repaint when the window moves. Real DWM acrylic was tried first: Qt makes frameless see-through windows layered on every flush, which Windows never blurs, so the window went invisible.
- **Easy new instance** (`YahuCreateDialog`): name, one click on a version card (the Yahu version first, then the newest releases, the rest in a list), Yahu mods on/off (Fabric loader + Fabric API from Modrinth, `installFabricApi()`), settings profile (remembers the last one, `YahuLastProfile`). "Import, modpacks and more options" opens the old `NewInstanceDialog`; the step wizard only runs from there.
- **Java is always automatic**: `createSetupWizard()` forces `AutomaticJavaSwitch`/`AutomaticJavaDownload` and instances default `AutomaticJava` to true, so there are no Java questions.
- **Custom title bar** (`launcher/ui/yahu/YahuTitleBar.*`, `MainWindow::nativeEvent`): on Windows the main window is frameless. `showEvent` adds `WS_THICKFRAME|WS_CAPTION|WS_MINIMIZEBOX|WS_MAXIMIZEBOX` back so snapping, the shadow and animations keep working; `WM_NCCALCSIZE` makes the whole window client area (and pulls a maximized window back onto the screen); `WM_NCHITTEST` gives resize borders and `HTCAPTION` over the bar except its buttons. The bar paints logo, name and minimize/maximize/close (red on hover). While a dialog is open the main window is disabled, so `YahuSheetHost` puts its own `YahuTitleBar` copy on top of each sheet (it moves the window with `startSystemMove()`); sheets now cover the whole window, below that bar.
- **Block look** (older, `launcher/ui/themes/YahuTheme.cpp`, tokens and shapes in `launcher/ui/yahu/YahuStyle.h`): everything looks like blocks in pixel art. `YahuStyle::rounded()` gives every painted shape stepped pixel corners and `blockEdges()` the 3D edges (light top and left, dark bottom and right); the stylesheet does the same for Qt widgets with 2px borders, buttons with a thick bottom edge that sinks in when pressed, inputs sunk into the surface and progress that fills in blocks. Each kind of thing has its own block color (`blockColor()`: grass, sky, gold, amethyst, copper, diamond, redstone): the sidebar entries, the top edge of panels (`yahuTone` property: sky, grass, amethyst, gold) and red buttons that delete something (`yahuDanger`). The home banner shows a sunset with a square sun, blocky clouds and grass on dirt hills (`YahuStyle::scene`); the window background is a dark wall of blocks with colored light. Gold while a game runs. Fonts: Unbounded (headings), Silkscreen (pixel labels), Instrument Sans (text). Nothing is taken from Minecraft itself: no textures, fonts or art.
- **Color palettes** (KAN-7): *Glass* (default: black with a violet accent), *Overworld* ( night blue with the sunset banner), *Black*, *Night Grass* (the first, moss-green look) and *Ocean* (blue with a cyan accent); the last three keep the night banner. Picked under *Settings > General > Theme*. `YahuStyle::applyPalette()` sets the tokens once at startup from the `YahuPalette` setting, before the theme builds its stylesheet, so a change shows after a restart. A new palette is one more entry in `YahuStyle::palettes()`.
- **Custom icon set** (`launcher/resources/yahu/icons`, generated by `generate.py`).
- **App shell**: a narrow icon rail with a sliding marker in `YahuSidebar`, a still backdrop in `YahuBackdrop` (the block wall, drawn once per size; the fireflies are gone), a small click effect in `YahuFxLayer` (a white pixel square that opens up and fades in a quarter of a second, a bigger one for Play), and the hero banner in `YahuHero` / `YahuPlayButton`: a pixel landscape with parallax (sunset or night, see the block look) where the selected instance's icon floats gently over the hills with a soft shadow on the ground. Kept simple on purpose: a turning icon and a pixel aura were tried and looked cheap.
- **No progress window when starting** (`launcher/LaunchProgress.cpp`): the launch no longer opens a window with progress bars. `LaunchController::onProgressRequested` sends the start's status and progress to `LaunchProgress`, and the banner shows one quiet line right under the Play button ("Downloading libraries, 42%, about 12 s left", the time estimated from the progress so far) and a thin grass bar along the banner's bottom edge. Once Java starts it says "Starting Minecraft" for a moment, then the line goes.
- **Instance cards** (`launcher/ui/instanceview/InstanceDelegate.cpp`): flat blocks that fade in staggered and lift a little on hover. The icon sits in a sunk-in slot like an inventory item; the selected card (gold while playing) gets a frame on the inside. "Last played" reads like "2 days 5 hours ago" (`Time::relativeAgo` in `launcher/MMCTime.cpp`).
- **Single window** (`launcher/ui/yahu/YahuSheetHost.cpp`): dialogs and secondary windows appear as frameless overlays over the main window, as a full page or a card. Behind a card the launcher is drawn from a snapshot and dimmed, because Windows doesn't reliably make these overlay windows see-through. Overlays are always parented to the top-level window: parenting one to a child widget made Qt give that part of the launcher native windows, and the click-effect layer (`YahuFxLayer`) then swallowed every real click while Minecraft ran (KAN-12). `main.cpp` also sets `AA_DontCreateNativeWidgetSiblings`, and the effect layer answers `WM_NCHITTEST` with `HTTRANSPARENT`, so this can't come back.
- **Servers tab** (`launcher/ui/yahu/YahuServersPage.cpp`, `launcher/ui/dialogs/ServerSettingsDialog.cpp`): see below.
- **Shop tab** (`launcher/ui/yahu/YahuComingSoon.cpp`): a preview of the cosmetics shop, not functional yet.
- English by default, no setup wizard (except for Java problems), no external links, one theme only. Own name, icon and data folder (`%APPDATA%\YahuClient`).

## Server hosting

`launcher/servers/ServerManager.cpp` keeps every server in `<data>/servers/<name>/` with its settings in `yahu-server.json`.

- Paper, Vanilla and Fabric are downloaded from their official sources; a fitting Java is picked by Minecraft version.
- `server.properties` is rewritten from the settings on every start; keys Yahu Client doesn't manage stay untouched.
- New servers start with a view distance of 24 chunks (vanilla uses 10); servers that already exist keep theirs.
- Closing the launcher saves and stops every running server (`ServerManager::shutdown`, called from `MainWindow::closeEvent`).
- A server never outlives the launcher (`launcher/servers/ServerProcesses.cpp`): every server process goes into a Windows job with `KILL_ON_JOB_CLOSE`, so when the launcher crashes or is ended in the task manager, Windows ends its servers too. Before that, such a server kept running unseen and held its folder and port; deleting failed with "could not be moved to the recycle bin".
- Servers left running by older versions are found through the Restart Manager (the Java process that has `server.jar` open). Starting the server first stops the old one with Ctrl+C, so it saves its world like after `stop`; deleting the server ends it right away.

**No port forwarding** (`launcher/servers/PortMapper.cpp`): while a server runs, Yahu Client asks the home router via UPnP (IGD) to forward its TCP port.

1. Search: SSDP `M-SEARCH` to `239.255.255.250:1900`, sent on **every** network adapter (Windows otherwise picks a virtual one from WSL or Hyper-V and the router never hears it).
2. The router's device description gives the `WANIPConnection` / `WANPPPConnection` control URL.
3. `AddPortMapping` with a one-hour lease, renewed every 50 minutes; routers that only allow permanent mappings (error 725) get lease 0.
4. `GetExternalIPAddress` shows the address for friends. An address in a private range or `100.64.0.0/10` means CGNAT or a second router: the page says friends can't reach this PC directly.
5. `DeletePortMapping` when the server stops or the launcher quits.

When the router has no UPnP or refuses (e.g. error 718, port taken by another device), the Servers page explains it and falls back to the manual port-forwarding hint. The first server start triggers the Windows firewall prompt for Java; it has to be allowed.

Tested with a Sagemcom F3896LG (Sunrise). Not covered yet: networks without any public address. That needs a relay server (planned on `yahuclient.net` with a small VPS).

**Server addresses** (`launcher/servers/AddressService.cpp`): every server can have a name, so friends join with `chris.yahuclient.net` instead of an IP.

- The name is set under *Address* in the server settings; a new server suggests the signed-in player's name. Typing is cleaned up as you go (lowercase, spaces become dashes), and the dialog says next to its buttons why it can't be saved yet (missing name, bad address, EULA not ticked).
- The Servers page shows the address big, with a small Copy button, and one short line about the state underneath (KAN-11). The LAN address is gone from the page.
- **Joining your own server by its name:** most home routers can't reach their own public address from inside (no NAT loopback), so on the hosting PC the name would fail with "Connection refused". `launcher/servers/LocalHosts.cpp` adds `127.0.0.1 <name>.yahuclient.net # Yahu Client` lines to the Windows hosts file, for all servers at once. There is no button for it: as soon as a server's address is live, `ServerManager::pointNamesHere` asks Windows (one UAC prompt) by itself if the name doesn't lead to this PC yet. It asks at most once per name while the launcher runs; a "No" is noted in the server console and asked again after the next launcher start. Minecraft still gets the port from the SRV record. Lines without the marker are never touched. Other PCs in the same home network still need the router to support NAT loopback.
- Once the router port is open, the launcher asks the address service (`services/dns-worker`, a Cloudflare Worker at `api.yahuclient.net`) to point the name at this PC. The first time it claims the name and keeps the returned secret in `yahu-server.json` (`addressSecret`).
- A port other than 25565 gets an SRV record, so friends never type a port. The Servers page shows and copies the name instead of the IP.
- Renaming or deleting a server gives the old name back. A name somebody else has shows as taken.
- No address is set up on CGNAT connections (nothing could reach them anyway).

The Cloudflare API token lives only in the worker as a secret; see `services/dns-worker/README.md` for the API, tests and deployment.

## Settings profiles (KAN-16, `launcher/minecraft/SettingsProfiles`)

Named sets of game settings, like *PvP* or *Building*, shared by every instance that picks one. A profile is a folder in the launcher's data folder (`settings-profiles/<name>`) holding Minecraft's `options.txt` (every setting and key binding) and the Yahu mod's `config/yahu.json` (crosshair, lyrics, sky, inventory, menu). An instance picks its profile on the **Settings profile** page of its settings (`ui/pages/instance/SettingsProfilePage`, instance setting `YahuSettingsProfile`), where profiles are also made (starting from that instance's settings), renamed (every instance on it follows) and deleted (instances on it keep their current settings as their own). Before an instance with a profile starts (`LaunchController`), the profile is copied into it; a new, empty profile instead starts from the instance's settings. When the game ends (`runningStatusChanged`), the instance's files go back into the profile, so a change made in the game reaches every instance on that profile. Files are written next to their target and swapped in, so a crash never leaves half a file. Instances without a profile keep their own settings, untouched. Profiles can be shared as files: **Profiles** in the side bar (`ui/dialogs/SettingsProfilesDialog`) makes a profile from any instance, imports and exports a `.yahuprofile` (a zip with just the shared files; on import everything else in the zip is dropped, and the profile is read into a `.importing` folder first so a broken file leaves nothing behind), renames and deletes. Tested in `tests/SettingsProfiles_test.cpp`.

### New instance and setup wizard

`NewInstanceDialog` keeps group and location behind an "Advanced options" switch. After an instance made from scratch (the `vanilla` page) is created, `MainWindow::addInstance` opens `InstanceSetupWizard` for it: mods (only with a mod loader), resource packs, shaders, then the settings profile. The browse steps reuse `ResourceDownloadDialog` (Modrinth, plus CurseForge when the build has a key) and run the chosen downloads in a progress dialog; every step can be skipped.

## In-game mod (KAN-4, `mod/`)

A Fabric mod (`yahu`, client only) for Minecraft 26.3, built with Gradle and Fabric Loom 1.19 against the versions Fabric instances for 26.3 ship (loader 0.19.5, Fabric API 0.164.0); it needs Java 25. 26.x is unobfuscated, so there are no mappings. The launcher ships `mods/yahu-mod.jar` and copies it into an instance before it starts (`launcher/minecraft/YahuMods.cpp`), but only into Fabric instances for 26.3 that have Fabric API: without Fabric API the game would refuse to start. An older copy is replaced, the instance log says what happened.

- **Look: glass in the rain** (`ui/GlassFx`, `ui/Warp`, `ui/Rain`, `ui/Glass`, `ui/Draw`, `ui/Background`, `ui/ClassicPanorama`, `ui/Icons`, `ui/Spaced`): planned as an interactive mockup first. Behind the menus the title panorama of Minecraft 1.18 (Caves & Cliffs) in black and white: it is not shipped (it belongs to Mojang); once, in the background, `ClassicPanorama` reads Mojang's version list and the 1.18 asset index, downloads the six pictures from Mojang's resource server, checks each SHA-1, turns them black and white and keeps them in `config/yahu/panorama-1.18.2`; `CubeMapTextureMixin` loads them in place of the current panorama (until then, or offline, the game's own shows). Minecraft blurs it (menu blur at least 6, `OptionsBlurMixin`; 0 stays off) and a neutral dark veil goes over it (`Background.tint`, also over the create world header, `CreateWorldScreenMixin`). **Every button in every menu** is glass (`AbstractButtonMixin`, its label drawn on the glass): smoky grey running into a darker bottom, a soft lip of light under the top, a rim bright along the top and fading down the sides, and a soft glare under the cursor kept inside the button (`GlassFx.button`). Icon buttons (language, accessibility, skins, friends) keep the warp open until their icon is drawn, so the icon leans too (`SpriteIconButtonMixin`; sprites under a warp are drawn from the GUI atlas through it, `GuiGraphicsExtractorMixin`). Sliders are glass with rain but don't lean (it would fight the dragging). Minecraft can blur only once per frame; a second blur (the Friends overlay over our blurred main menu) is skipped instead of crashing (`GuiRenderStateMixin`). They **lean towards the cursor**: the side under the cursor goes back, they sink while pressed, and settle on a spring. Minecraft's GUI is flat, so this is real perspective of our own: while a `Warp` is active, Draw turns each shape's corners in 3D about the element's middle, projects them and hands the four points to the GUI as an element of our own (`Warp.Quad`, a `GuiElementRenderState` with free corners); text is placed and scaled like the glass under it. **Rain runs down them** (`Rain`): every drop has a mass that grows with its area, fine beads cling, heavier drops are pulled down, the glass's friction is a smooth noise field so a running drop hesitates, speeds up and swerves, it leaves beads behind and swallows the ones in its way, touching drops merge (areas add, momentum kept), and leaning the pane tips its gravity. Only drops lying wholly on the glass are drawn, checked against its rounded shape with their radius, so nothing hangs over an edge into the air (on the logo, only on its tile). Strong rain by default; rain level, leaning, the Realms button and the panorama are settings of the **Menu** card in the Yahu menu. Switching the Menu card off brings back Minecraft's own menus everywhere (`ui/Look.on()` is checked by every hook that restyles them: buttons, sliders, widget sprites, lists, backgrounds, fonts, the main menu's layout, logo, splash and corners, the blur minimum, the panorama); only the Yahu menu keeps its look, and the Yahu Mods button stays in the main and pause menus. Labels of the main and pause menu are spaced capitals (`ui/Spaced`). Shapes are drawn in real screen pixels (`ui/Draw`) with disk and ring textures made for their exact size; icons and the logo are signed-distance shapes painted at the exact size shown (`Tex.shape`). Text is crisp: the Yahu fonts exist once per GUI scale (`font/ui_N`, `display_N`, `heading_N`), sampled linearly (`FontTextureMixin`), without hard drop shadows (`GuiTextRenderStateMixin`). Instrument Sans for text, Unbounded for headings (OFL; license texts are `font/ofl-*.txt`).
- **Yahu menu** (`ui/YahuScreen`): the **Yahu Mods** button (violet) in the button column, under Realms on the title screen and under Back to Game in the pause menu, or Right Shift to open it (`InputConstants.KEY_RSHIFT`; 26.x has its own key codes). Laid out like the big PvP clients, in one floating glass panel: first every mod as a card in a grid (icon in the mod's color, name, tagline when every card has room for it, and an ENABLED / DISABLED bar along the bottom that switches it), as many columns as fit (cards at least 84 wide), scrolling if they don't fit. A click on a card opens that mod's settings: a back arrow, the name and a switch in the header, then the description, a live preview and the settings in grouped cards, scrolling smoothly. Esc goes back from the settings to the grid, then closes the menu. Controls (`ui/Control`): sections, toggles, sliders (int or float, with units), choices (side by side with a sliding highlight when they fit, arrows when not), color dots, button rows that wrap, notes. Settings are saved to `config/yahu.json`; older files are upgraded.
- **Minecraft's own screens** (`mixin/`, drawing in `ui/BlockWidgets` and `ui/ModernSprites`): buttons are glass that frosts brighter with a light edge on hover, sliders fill with a brighter frost up to the value and have a slim white knob, text fields are a darker pane whose edge lights up while typing, checkboxes are glass (white when ticked), the chosen tab is a frosted pill, list rows select with a glass pane (`SelectionListMixin`), scroll bars are thin white pills (`GuiGraphicsExtractorMixin` on `blitSprite`). Menu text uses the Yahu UI font (`ui/MenuFont`): while a screen is built and drawn (`ScreenMixin` around `init` and `extractRenderStateWithTooltipAndSubtitles`), text without a font of its own is measured (`StyleMixin`) and recorded (`GuiTextRenderStateMixin`) in Instrument Sans, so labels fit and center; chat, HUD and text in the world keep Minecraft's font. The title screen shows a **YAHU / CLIENT** word mark instead of the Minecraft logo (`TitleScreenLookMixin`) and no splash text (`SplashRendererMixin`).
- **Main menu layout** (`ui/TitleLayout`): centered and calm. The Yahu logo (a glass tile with a Y of three round strokes and a violet dot where they meet, `Icons.LOGO_A`; it leans to the cursor and gets rained on like the buttons) with YAHU / CLIENT in spaced capitals under it (`TitleScreenLookMixin`, instead of the Minecraft logo; no splash text, `SplashRendererMixin`), then a short column of glass buttons: Singleplayer, Multiplayer, buttons other mods add like Mod Menu's "Mods", Yahu Mods in violet glass, and Quit a little quieter at the end. Realms (a paid Mojang subscription few people use) is hidden unless turned on in the Menu card. Settings is a gear in a row at the bottom with Minecraft's own small buttons. The version line and the copyright are small, thin and faint (`TitleScreenCornerMixin`, `PlainTextButtonMixin`). It moves and restyles the widgets the screen built (after `ScreenEvents.AFTER_INIT`), so every button keeps working. The pause menu keeps its layout but gets the same glass buttons (`TitleLayout.restyle`). The mixins are not required (`defaultRequire: 0`), so a clash with another mod can't crash the game.
- **Crosshair** (`crosshair/`): replaces the vanilla crosshair through `HudElementRegistry.replaceElement` while it is on. Drawn in real screen pixels whatever the GUI scale, so a 1 px line is 1 px. Built from parts that combine: arms (none, cross, T, X) with length, thickness and gap (the gap may go below zero), a center dot of any size (round as a smooth disk, or square, own color optional) and a ring (radius, thickness), painted for exactly its radius and thickness with its edge smoothed over a pixel (`Tex.shape`), not stacked from squares. Color, opacity, outline width, color and opacity. Presets: Classic, Dot, Pro, Circle, Big. PvP: another color while aiming at a player or mob, a hit marker (color, size, time), the attack charge as a bar or a ring, and a spread that opens it while moving. `CrosshairGeometry` builds the rectangles, so the shapes are tested without a game.
- **Lyrics** (`lyrics/`): karaoke for the song playing anywhere on the PC.
  - `now-playing.ps1` reads the Windows media session (Spotify, browsers, any app in the Windows media overlay) and prints title, artist, album, length, position and play state as JSON lines; `MediaWatcher` keeps it running while the mod is on; the script stops by itself when the game that started it is gone (closed or crashed). The position is extrapolated between reports.
  - `LyricsService` asks [LRCLIB](https://lrclib.net) for time-stamped lyrics (exact match with the song's length first, then a search), once per song. Nothing is bundled: the mod and the repository contain no song texts (the tests use made-up lines).
  - `SyncedLyrics` reads LRC, including enhanced LRC with a stamp per word; without word stamps the line's time is spread over the words by their length.
  - `LyricLayout` places the words: wrapped into centered rows within the line width (a share of the view, so a long line never runs off; the sky and the screen convert it differently), or for **Kinetic** stacked like a poster, each word with its own size and tilt from a pattern picked by the line, big words on a row of their own.
  - `LyricsPainter` animates them, the same in the sky and on the screen: **Line** colors the sung part in letter by letter, **Word by word** pops each word in when it is sung (scale with a little overshoot, rising, fading in), **Kinetic** does the same on the poster layout. Settings: font (Minecraft, Unbounded, Instrument Sans, Bebas Neue, Archivo Black, Righteous, Pacifico, Bungee, Silkscreen; the new ones are OFL fonts from Google Fonts). Every TTF face comes in three sharpness tiers (`font/lyrics_<face>_4|8|14.json`, rasterized at 4, 8 and 14 pixels per font pixel); each frame the text is drawn from the tier closest to its real size on screen (`LyricsFont.forScale`, from the view angle a font pixel covers in the sky, or the GUI scale on screen), since font textures have no mipmaps), size, height, line width, pop strength, outline width (0 to 3 font pixels in quarter steps) and color, sung and text colors, a gradient along the line to a color of its own, uppercase, next line, song title. **Looks** are ready-made combinations of typeface, colors and outline: Clean, Neon, Sunset, Poster, Dreamy, Arcade, Retro.
  - The outline is copies of the text around a circle of the outline's width (`OutlineRing`, 16 to 20 copies plus an inner ring at half the width, so the edge is even and round), so it is equally thick in every direction at any width. In the sky the copies sit a little behind the text (`SkyWorldRenderer.OUTLINE_DEPTH`) instead of in its plane, where they fought over the same depth and flickered as the camera moved.
  - Where: **In the sky** (default, `SkyWorldRenderer`, drawn in the level render 20 blocks away at a fixed compass direction and height, placed relative to the camera so it hangs like a cloud; `SkyAnchor` moves it in front only when a new line starts out of view) or **Follow view** (`SkyLyricsRenderer`, on the screen).
- **Skybox** (`skybox/`, `mixin/SkyRendererMixin`): replaces the sky (color, sun, moon, stars) with a cube-map cube, drawn like the End's sky with the `END_SKY` pipeline. Built-in skies are painted by the mod itself pixel by pixel from the viewing direction (`SkyboxGenerator`, value noise and math, no outside pictures): Black hole (the stars behind lensed with the lens equation, pulled into an Einstein ring and doubled; a thin photon ring; a streaky disk seen almost edge on crossing in front of the shadow, brighter and whiter on the side turning towards us; its far side bent into a narrow arc hugging the shadow over the top and a faint one under the bottom), Clear day, Golden hour, Aurora night, Nebula. Your own pictures go into `config/yahu/skyboxes` (Open folder in the menu): a panorama twice as wide as high, or a cube cross 4 by 3. Faces are 1024 pixels, painted in parallel in the background, with 3 by 3 samples per pixel where the sky has fine detail (around the black hole); then the atlas (3 by 2 faces, each with a border painted from beyond its edge so filtering never shows seams) is uploaded. Settings: brightness, rotation, darker at night (follows the normal sky's brightness), overworld only, clouds (off by default under a custom sky: `CloudRendererMixin` skips both ways Minecraft draws them while the custom sky is up). The menu shows a small panorama preview. Under a custom sky the fog takes the sky's color just above the horizon (measured once the sky is painted, at the sky's brightness, `FogRendererMixin`), so the far land fades into the sky instead of into Minecraft's blue: no light line between the ground and the sky.
- **Inventory** (`inventory/InventoryLook`): the hotbar and the simple inventories (player inventory, chests, shulker boxes, dispensers and droppers, hoppers, crafting table) in a look that matches the menus. **Like the Yahu menu** (on by default): the panel is the menu's dark glass with a light rain on it (`GlassFx.panel`), slots are small glass panes, the chosen hotbar slot a brighter one with an accent line. Turned off, one of four styles (Glass, Minimal, Neon, Soft) with an accent color, opacity and slot roundness, and presets (Glass, Clean, Neon, Candy, Toxic). The hotbar, its selection, the offhand slot and the slot highlights are Minecraft sprites, swapped in `ui/ModernSprites`. The panels of the player's inventory, chests, shulker boxes, dispensers and hoppers are textures that are nothing but a panel and slots: their blit is skipped (`GuiGraphicsExtractorMixin`) and a panel with a slot under every slot of the menu is drawn instead (`AbstractContainerScreenAccessor` for the position), so it fits a chest of any size; the inventory gets its player frame and crafting arrow back. Their titles turn light (`ContainerLabelsMixin`) only on screens that were redrawn. Other blocks (furnaces, anvils, ...) keep Minecraft's look.
- **Packs** (`packs/Modrinth`, `packs/PackBrowser`, `ui/PackControls`): a page in the Yahu menu to find resource packs and shaders on Modrinth and install them with one click. It searches Modrinth (kind, text, order; packs made for the running game version first, otherwise the best of all versions), picks the newest file made for this game version, downloads it next to a `.part` name, checks its SHA-512 and only then moves it into the instance's `resourcepacks` or `shaderpacks` folder (resource packs also reload the pack list). The card has no on/off switch (`ModEntry.enabled` is null). Shaders still need a shader mod such as Iris. Tested in `ModrinthTest` and in the game test (live search).
- **In-game test** (`src/gametest`, `gradlew runClientGameTest`): starts the game and takes screenshots of the title screen, options, every page of the Yahu menu, the crosshair, the lyrics in every style (made-up lines), a lyrics look preset, every built-in sky, the inventory with a few items, the hotbar and the pause menu. Live lyrics stay off there.

Build it before the launcher's install step (the install takes `mod/build/libs/yahu-mod.jar` if it is there):

```bat
cd mod
set JAVA_HOME=%APPDATA%\YahuClient\java\java-runtime-epsilon
gradlew build
```

`gradlew build` also runs the unit tests (LRC parsing and word times, layout and wrapping, crosshair geometry, sky painting and seams, sky anchor).

## Building (Windows)

You need: VS 2026 Build Tools (C++), Qt 6.11.2 `msvc2022_64` (with qtimageformats and qtnetworkauth) under `C:\Qt`, CMake, Ninja and JDK 17.

```bat
scripts\yahu-build.bat
```

The result ends up in `install\yahuclient.exe`.

## Tests

Tests live in `tests/` (Qt Test, one `LauncherTests` executable). Yahu's own:

- `PortMapper_test.cpp`: a fake router on localhost answers the UPnP calls; covers opening, the lease fallback, refused and taken ports, CGNAT detection, closing, stopping while opening and parsing router descriptions.
- `YahuServer_test.cpp`: server settings round trip through JSON, `server.properties` writing and escaping, install state.
- `RelativeTime_test.cpp`: the "2 days 5 hours ago" texts.
- `AddressService_test.cpp`: a fake address service; covers claiming, updating, taken names, lost secrets, offline service and name rules.
- `LocalHosts_test.cpp`: reading and rewriting the hosts file without touching other lines, dropping anything that isn't a host name.
- `YahuMods_test.cpp`: which instances get the Yahu mod (Fabric, Minecraft 26.3 or 26.3.x, Fabric API present).
- `ServerProcesses_test.cpp` (needs `java` on the PATH, Windows only): a small Java program stands in for a server; covers finding the process that holds `server.jar`, stopping it so its shutdown hook (the world save) runs, and that a tied server ends when its launcher is killed.

The address service has its own tests: `cd services/dns-worker` and `node --test`.

Run them from the build folder with Qt's `bin` on the `PATH`:

```bat
set PATH=C:\Qt\6.11.2\msvc2022_64\bin;%PATH%
cd build
ctest -C Release --output-on-failure
```

Prism's `FileSystem` test currently fails on Windows; it is unrelated to the Yahu code.

## Releasing

1. Bump `Launcher_VERSION_MAJOR/MINOR/PATCH` in `CMakeLists.txt` (through a pull request).
2. Build the mod (`mod\gradlew build`, see above), then the launcher, then install into `install\` (`cmake --install build --config Release --prefix install`); the install puts the mod into `mods\`.
3. Make the installer with [NSIS](https://nsis.sourceforge.io): copy `install\` to `build\stage\`, add the VC++ runtime DLLs from `VC\Redist\MSVC\<version>\x64\Microsoft.VC145.CRT`, then run from `build\stage\`:
   ```bat
   makensis -NOCD ..\program_info\win_install.nsi
   ```
   This writes `build\YahuClient-Setup.exe` (script template: `program_info/win_install.nsi.in`).
4. `gh release create vX.Y.Z build\YahuClient-Setup.exe --title "Yahu Client X.Y.Z" --notes-file <notes>`.

The link `https://github.com/Chrigu-san/YahuClient/releases/latest/download/YahuClient-Setup.exe` always points at the newest installer.

## Working together

- `main` is protected: changes only through pull requests (also for admins), no force pushes, open review conversations block the merge.
- Branches: `<type>/<TICKET>-<short-name>`, e.g. `feature/KAN-12-cosmetics-shop` (types: `feature`, `fix`, `ui`, `chore`, `docs`).
- Commits in English, imperative summary line, Jira key first when there is a ticket.
- **Every change updates the docs in the same pull request**: this file, `README.md` and the Discord texts in `discord/` (player features and history in `features.md`, team rules in `dev-workflow.md`).

## Microsoft login (required for playing)

Prism's Microsoft client ID belongs to Prism and must not be used in a rebrand. Yahu Client needs its own:

1. In the [Azure Portal](https://portal.azure.com) → *App registrations* → *New registration*:
   - Supported account types: **Personal Microsoft accounts only**
   - Redirect URI: platform **Mobile and desktop applications**, URIs `http://localhost` and `yahuclient://oauth/microsoft`
   - Under *Authentication*, turn on **Allow public client flows**.
2. Copy the **Application (client) ID**.
3. Request access to the Minecraft API from Mojang for this client ID (form: <https://aka.ms/mce-reviewappid>). Until Mojang approves it, login fails at the "Minecraft profile" step.
4. Enter the ID either:
   - in the launcher under *Settings → APIs → Microsoft Authentication* (no rebuild needed), or
   - in `CMakeUserPresets.json` as `Launcher_MSA_CLIENT_ID` and rebuild.

`CMakeUserPresets.json` is listed in `.gitignore`, so keys never end up in the repo.

## CurseForge

The CurseForge API key is also Prism's and has been removed. Modrinth works without a key. For CurseForge, request your own key at <https://console.curseforge.com> and enter it under *Settings → APIs*.

## License

Yahu Client is a fork of Prism Launcher and, like it, is licensed under the **GPL-3.0** (see `LICENSE` and `COPYING.md`). Anyone distributing the launcher must also publish its source code. The Prism, PolyMC and MultiMC credits must stay in place.
The fonts are licensed under the SIL Open Font License (`launcher/resources/yahu/fonts/OFL-*.txt`).
Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.
