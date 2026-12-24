# I'm Tweakin

A mod for Minecraft 26.4, for both Fabric and NeoForge, with 108 features across seven categories and three tools (Waypoints, Screenshots and Seed Map), plus the Interface settings page. This checkout builds version **1.0.2**. See [project progress](PROGRESS.md#verification-and-remaining-work) for test coverage and outstanding release checks.

![The HUD with all modules on in Glass style](docs/screenshots/hud.png)

- **Minecraft:** 26.4.x (built and tested on 26.4)
- **Loaders:** Fabric (`fabric-loader` 0.20.1+) or NeoForge (26.4.0.34-beta+). One codebase, one jar per loader, same features on both.
- **Fabric dependencies:** [Fabric API](https://modrinth.com/mod/fabric-api) 0.169.4+26.4 or compatible newer build for 26.4
- **Fabric optional:** [Mod Menu](https://modrinth.com/mod/modmenu) (adds a config button in the mods list). NeoForge has a config button in its own mods list.
- **Java:** 25

## Contents

- [Screenshots](#screenshots)
- [Installing](#installing)
- [Using the mod](#using-the-mod)
- [Multiplayer notes](#multiplayer-notes)
- [Full List of Modules](#full-list-of-modules)
  - [PvP](#pvp) | [HUD](#hud) | [Camera](#camera) | [Inventory](#inventory) | [Survival](#survival) | [Automation](#automation) | [Cheats](#cheats) | [Tools](#tools)
- [Development](#development)
- [License](#license)

## Screenshots

These screenshots predate the responsive layout changes.

| | |
|---|---|
| ![Unified Bar & Combat HUD](docs/screenshots/hud_unified.png) **Combat & Info HUD** | ![Seed map](docs/screenshots/seed_map.png) **Seed Map** |
| ![All modules](docs/screenshots/menu_all.png) **The menu** | ![Search](docs/screenshots/menu_search.png) **Search** |
| ![Module settings](docs/screenshots/menu_module.png) **Module settings**  | ![General & Server Compatibility](docs/screenshots/menu_general.png) **Settings** |
| ![Totem doll](docs/screenshots/totem_doll.png) **Better Totem**  | ![Container tools](docs/screenshots/container.png) **Inventory tools**  |
| ![Tooltip previews](docs/screenshots/tooltips.png) **Tooltip previews**  | ![World overlays](docs/screenshots/world_overlays.png) **Waypoints, breadcrumbs, and trajectories** |
| ![Better F3](docs/screenshots/better_f3.png) **Better F3**  | ![HUD editor](docs/screenshots/hud_editor.png) **HUD editor** |

## Installing

Each release has one jar per loader, named after it. Use the one for your loader and remove any older copy first.

| Loader | Jar |
|---|---|
| Fabric | `im-tweakin-fabric-<version>.jar` |
| NeoForge | `im-tweakin-neoforge-<version>.jar` |

**Fabric**

1. Install [Fabric Loader](https://fabricmc.net/use/) 0.20.1 or newer for Minecraft 26.4.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) in your `mods` folder.
3. Put `im-tweakin-fabric-<version>.jar` from [Releases](https://github.com/YotGun/im-tweakin/releases) in `mods`.
4. Optionally install [Mod Menu](https://modrinth.com/mod/modmenu).

**NeoForge**

1. Install [NeoForge](https://neoforged.net/) 26.4.0.34-beta or newer for Minecraft 26.4.
2. Put `im-tweakin-neoforge-<version>.jar` from [Releases](https://github.com/YotGun/im-tweakin/releases) in `mods`. Nothing else is needed.

Most features work with a client installation alone. For server approvals and supported gameplay grants, install the same loader's jar on the server too (plus Fabric API on Fabric). Connected Textures' offer to download Continuity is Fabric-only, since Continuity has no NeoForge build for 26.4; the built-in connected glass works on both.

## Using the mod

- Open the menu from the I'm Tweakin button on the title screen or pause menu, or from Mod Menu. Its shortcut is **Right Shift**, the only key the mod binds by default. Search by typing, browse categories or use **Enabled** to see active switches. Some pages control vanilla settings directly.
- Bind any module in its **Key Binds** section. Minecraft Controls only lists the menu key, to keep that list short. Every other shortcut starts unbound. Each module has one key: for Freecam and Autoclicker it switches the module, and switching them on starts them. Zoom, Freelook, Sort and similar keys only work while their module is on. Settings-only pages open directly. Fullscreen and Exclusive Fullscreen remain in vanilla video settings.
- **Vanilla** turns off module switches and preserves preferences. Two split-stack fixes stay active. A quick Shift-click after placing a half stack no longer moves all matching stacks, and immediately picking up that half no longer gathers the whole stack.
- **PvP** skips Better Totem when its saved Auto Totem setting would arm automation. Displaying the totem counter or clicker status in Edit HUD never starts automation.
- HUD cards can move and shrink temporarily when space runs out. Unified Bar groups four readouts. Better Tab List uses **Page Up**, **Page Down** and **Home** to find your page. Seed Map uses compact controls on narrow screens.
- With the relevant modules enabled, use **Ctrl+F** for Container Search and the Recipes button or your bound key for Recipe Lookup. Remote recipes are vanilla estimates. Sorting keeps special-click items and locked slots in place. Bundles and shulker boxes stay put unless **Sort Bundles & Shulker Boxes** is on.
- Villager Trade Refresh previews the pair before breaking a lectern. Aim at the highlighted lectern and press the start key again within five seconds to confirm. Stop if the selection looks wrong.

## Multiplayer notes

Respect server rules. Server Compatibility Mode spaces inventory operations, limits clicking and uses Sneak for Safe Walk. It disables Auto Elytra and cursor gathering, and some actions require supplies in the hotbar or hands. It cannot guarantee anticheat compatibility.

### Cheats and approvals

All nine cheat switches start off. A saved switch only runs in a world when the player has vanilla gamemaster permission (normally cheats enabled for the host or operator level 2+) or the server has explicitly approved that module. A locked switch keeps its saved preference. Approval alone leaves a saved-off switch off. Locked modules are hidden by default.

Operators with level 2 permissions can use either command root. For example,

```text
/imtweakin list
/tweakin enable flight
/imtweakin disable flight
/tweakin disable all
```

Both changes accept `all` or one of `flight`, `boat_fly`, `xray`, `block_highlights`, `entity_outlines`, `air_place`, `no_click_cooldown`, `scaffold` and `no_fall`. The allowlist applies to everyone in that world. **Disable all** clears approvals. Gamemaster permission still applies. Servers without the mod grant no approvals. This policy governs cooperating clients and the mod's own server grants.

Server approvals start empty and are saved in `imtweakin.json` beside `level.dat`. Failed grants stay off. Failed revocations take effect in memory and retry automatically. If a command reports unsaved changes, correct storage permissions or disk space, repeat the revocation and check `list` before restarting. An older policy on disk can return after restart.

Flight needs an existing ability or a compatible server grant. Double-tap jump once available. With the mod’s survival grant, ordinary falls still cause damage when you are not actively flying. No Fall requires compatible server support and covers ordinary fall damage, with exceptions for elytra gliding and the configured mace option. Verify protection in a safe test world. Boat movement and block placement remain subject to normal server validation.

### Settings and privacy

Back up `config/imtweakin.json` and `config/imtweakin-data.json` before upgrading. The first holds preferences, including manually entered templates. The second can contain locks, waypoints, seeds, sign text and Ender Chest contents. Treat both files and backups as private.

- Last-sign capture requires Sign Copy and Copy Last Sign. Ender Chest capture requires Shulker Box Preview and its Ender Chest setting, a standard three-row translated chest and a server contents update. Clear saved data from the relevant module page while in the world.
- Data uses the player UUID and a key derived from the save folder name and seed, or the lowercased server address. Reusing the same identity can reuse previous data. Keep a backup before renaming saves or changing server addresses.
- In General, **Import old locks and waypoints here** claims legacy entries for the active account and world. Older unscoped sign text, chest contents and global seeds are excluded from automatic migration. Older settings get a versioned backup on upgrade.
- If General reports a save problem, check the log and disk access. Invalid or newer settings are left read-only for the session. Repair or restore the file with the game closed. Temporary write failures retry while the game is running.

## Full List of Modules

### PvP

- Attack Cooldown
- Better Hitboxes
- Better Totem
- Clear Water & Lava
- Damage Tilt
- Hit Color
- Low Fire
- Low Shield
- Particles
- Pearl Cooldown
- Potion Visuals
- Shield Cooldown
- Short Sword
- SOCD / Snap Tap
- Target Info

### HUD

- Armor Bar Colors
- Better Boss Bars
- Better Crosshair
- Better Locator Bar
- Better Tab List
- Clock
- Combo & Reach
- Coordinates
- Entity & Chunk Info
- Food Info
- FPS
- Hand View
- Held Item Info
- Keystrokes
- Music & Jukebox HUD
- Name Protect
- Ping & TPS
- Potion HUD
- Speed
- WAILA

### Camera

- Connected Textures
- Custom Sky
- Dynamic Lighting
- FOV Effects
- Freecam
- Freelook
- Fullbright
- Glowing Ores
- Item Physics
- Motion Blur
- Mouse Tuning
- No Render
- Third Person
- Time Changer
- View Bobbing
- Weather Changer
- Zoom

### Inventory

- Bundle Preview
- Container Quick Actions
- Container Search
- Dark Mode
- Durability Info
- Food & Potion Info
- Hotbar Swap
- Inventory Sorting
- Item Lock
- Map Preview
- Mouse Tweaks
- Pickup Notifications
- Recipe Lookup
- Shulker Box Preview

### Survival

- Armor HUD
- Auto Reconnect
- Beacon Range
- Better Chat
- Better F3
- Block Outline
- Breadcrumbs
- Death Coordinates
- Durability Warning
- Horse & Mount Stats
- Light Overlay
- Mute When Unfocused
- No Axe Strip
- Placement Preview
- Radius Overlays
- Safe Walk
- Sign Copy
- Sound Blocker
- Toggle Sprint & Sneak
- Tool Protection
- Trajectories

### Automation

- Anti AFK
- Auto Elytra
- Auto Fish
- Auto Replant
- Auto Replenish
- Auto Respawn
- Auto Tool
- Autoclicker
- Villager Trade Refresh

### Cheats

- Air Place
- Block Highlights
- Boat Fly
- Entity Outlines
- Flight
- No Click Cooldown
- No Fall
- Scaffold
- XRay

### Tools

- Screenshots
- Seed Map
- Waypoints

## Development

Requires JDK 25. This checkout pins Loom 1.19.7 (Fabric) and ModDevGradle 2.0.151 (NeoForge). The build runs JUnit tests and inspects the packaged Fabric jar. After Gradle has cached the client dependencies and assets, use Python 3 to run either interactive Fabric smoke fixture with a graphical session. Each runs a test-only client in a separate temporary project and creates its own survival world.

```sh
python tests/audit_client.py
python tests/audit_client.py --no-mod-menu
```

```sh
./gradlew build                 # builds fabric/build/libs/im-tweakin-fabric-<version>.jar and neoforge/build/libs/im-tweakin-neoforge-<version>.jar
./gradlew :fabric:runClient     # dev client on Fabric
./gradlew :neoforge:runClient   # dev client on NeoForge
./gradlew :fabric:runServer     # dev dedicated server on Fabric (:neoforge:runServer for NeoForge)
```

Open the folder in IntelliJ IDEA (recommended, with the Minecraft Development plugin) or VS Code and import it as a Gradle project.

### Layout

One codebase: almost everything lives in `common` and is compiled into both jars. The loader projects only hold the small glue that talks to each loader's API.

- `common/src/main/` — shared code that runs on client and server, mixins in `dev.yotgun.imtweakin.mixin`
- `common/src/client/` — shared client-only code, mixins in `dev.yotgun.imtweakin.client.mixin`
- `fabric/` — Fabric entrypoints, `fabric.mod.json`, Mod Menu integration and the Fabric renderer model wrapper
- `neoforge/` — NeoForge entrypoints, `neoforge.mods.toml`, NeoForge screen hooks and model wrapper

Shared code never imports a loader: it reaches loader features through `Platform` and `ClientPlatform`, which each loader implements. Pushes to `main` with a new version publish a GitHub Release with both jars.

## License

Licensed under the [GNU General Public License v3.0](LICENSE).
