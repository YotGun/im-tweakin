# I'm Tweakin — Features & Progress

The single source of truth for what the mod should do and how far along it is.
Update the status of an item **as soon as it is finished**.

**Status legend**

- `[ ]` not started
- `[~]` in the menu (toggle and settings exist and are saved) but the feature itself does nothing yet
- `[x]` done and tested in game (anything listed after *Not tested yet* still needs a manual check)

Numbers match the original feature list. Numbers that are missing (7, 8, 74, 76, 78, 79, 80) were
deliberately left out and should **not** be implemented.

---

## Project-wide requirements

These apply to every feature. Re-check them at the end of each phase.

- [x] Fabric, Minecraft 26.4, Fabric API is the only required dependency.
- [x] Client-side mod (`"environment": "client"`). Designed for singleplayer; multiplayer use is at the player's own risk.
- [x] Every feature has its own on/off toggle. Off = exactly vanilla behaviour.
- [x] **Vanilla** button: turns every feature off (keeps their settings so they can be turned back on).
- [x] **PvP preset** button: turns on the PvP-related modules in one click.
- [x] One design language for the menu, the HUD editor, the slime chunk map, toasts and every HUD element (Phase 7): dark rounded surfaces, one accent colour (changeable), no text shadows on backgrounds, the vanilla font and click sounds. Replaces the earlier vanilla-widget look on purpose.
- [x] Text is translatable (lang file) and drawn with the vanilla font, so font packs still apply. The menu and HUD backgrounds are drawn by the mod, so GUI resource packs no longer restyle them.
- [x] The menu can be found without Mod Menu or the key: a button on the title screen and pause menu (can be turned off), and a one-time hint toast until the menu has been opened.
- [x] Sounds use only sound events that already exist in the game.
- [x] Mod Menu integration (config button in the Mods list). Mod Menu stays optional.
- [x] Performance: no per-frame allocations or heavy work when a feature is off; compatible with Sodium and other performance mods (avoid replacing renderers; prefer small, targeted mixins).

---

## Phases

| Phase | Scope | Status |
|---|---|---|
| 1 | Settings system, Minecraft-style menu, Vanilla & PvP presets, Mod Menu, open-menu keybind | **Done** (2026-12-15) |
| 2 | PvP visuals (1–18, except 9), PvP HUD (19–32) and the HUD editor (41) | **Done** (2026-12-16) |
| 3 | General HUD (33–40), Camera (42–48, freecam) and hide hand while zoomed (9) | **Done** (2026-12-16) |
| 4 | Inventory & items (49–60), including the split-stack shift-click bug fix | **Done** (2026-12-16) |
| 5 | Survival QoL (61–75) | **Done** (2026-12-16) |
| 6 | Automation (77, autoclicker) | **Done** (2026-12-16) |
| 7 | UI redesign: new menu, HUD editor, seed map and HUD style; title/pause menu buttons | **Done** (2026-12-16) |

---

## Phase 1 — Foundation

- [x] Settings model: module toggle + typed settings (toggle, slider, choice, color, text, linked vanilla option)
- [x] Save/load to `config/imtweakin.json`
- [x] Main menu: category buttons, presets, key binds shortcut
- [x] Category screen: one row per module (toggle + "Options..." button)
- [x] Module screen: all settings for one module, reset-to-defaults button
- [x] Color picker screen (presets + RGB/alpha sliders + hex box)
- [x] Vanilla preset (with confirmation)
- [x] PvP preset
- [x] Keybind to open the menu (default Right Shift, changeable in Controls)
- [x] Mod Menu config button
- [x] English lang file for every module and setting

---

## Phase 2 — PvP visuals & HUD

- [x] HUD system: one Fabric HUD layer (drawn before chat, hidden with F1/F3) that draws every enabled HUD element; elements are anchored to the nearest screen edge so they stay in place when the window is resized
- [x] HUD editor (41): drag to move with snapping to edges and centre, scroll to resize, right-click to reset; opened from the main menu or any HUD module's screen; works from the title screen (item elements show a placeholder there) and in a world
- [x] Combat tracker: CPS, combo, reach and last target, used by several HUD elements. Hits are confirmed by the server's damage event, so it works the same in singleplayer and multiplayer
- [x] TPS tracker: integrated server tick time in singleplayer, world-time packets in multiplayer
- [x] ~~Vanilla look: tooltip background, heart and effect sprites~~ — replaced by the shared HUD style in Phase 7 (effect sprites and item bar colours are still vanilla's)
- Tested in game with a temporary script (flat test world, screenshots and log checks), not by hand. Clicking and dragging in the HUD editor, and real mouse clicks for CPS, were not tested.

---

## Phase 7 — UI redesign

One design language for every screen and the HUD. Shared pieces live in `gui/ui` (theme colours, rounded
shapes, glyphs, switch, slider, segmented choice, buttons, text field, key bind, colour picker, toast).

- [x] Menu (`gui/menu/TweakinScreen`): one window with a sidebar (search, All, the 7 categories, General, Edit HUD) and a content area with a breadcrumb and Back. Feature tiles toggle with their switch and open their page with a click. Typing anywhere searches (names, settings, key binds, descriptions); Esc clears search, then goes back, then closes. The menu reopens where it was left.
- [x] Feature pages: header with icon, description and on/off switch; settings card with per-setting reset; the feature's key binds (rebind in place, conflicts in yellow); Edit Position / Open Seed Map / F3 buttons where they apply; waypoints edited inline; Reset to Defaults with a second-click confirm.
- [x] Vanilla options shown in the menu (e.g. FOV effects, toggle sprint) use the same controls and still change the vanilla setting.
- [x] General page: presets (Vanilla asks for a second click), Interface settings (accent colour, HUD backgrounds and opacity, title/pause buttons, animations), the menu key, version.
- [x] Colour picker: saturation/brightness square, hue and opacity bars, the 16 dye colours, hex box, Default; changes apply live.
- [x] HUD editor: dock with Elements / Reset All / Done and the shortcuts, at whichever edge (top or bottom) covers less of the HUD; Elements list toggles elements without leaving; snapping to screen and other elements with guide lines; name and size chip while resizing.
- [x] Slime chunk map replaced by the Seed Map (see 39).
- [x] HUD: every element on the same rounded chip (opacity adjustable, can be turned off for plain shadowed text); labels soft grey, values bright; green/yellow/red only where it means something (ping, TPS, durability, target health); keystrokes light up in the accent colour; pickup lines get one chip each; target info has a health bar.
- [x] Entry points: menu button in the title screen's and pause menu's icon row; first-run toast ("Press Right Shift or click the slider icon") until the menu has been opened once.
- Tested in game with a temporary script (screenshots of every menu page, the colour picker, search, the HUD editor and the slime chunk map on the title screen and in a flat test world; the HUD with and without backgrounds; the pause menu button), not by hand. Clicking, dragging, typing and the dock switching edges while dragging were not tested.
- [x] 2026-12-17 — Menu polish: closing is now the opening animation played backwards (same length, no pause in the middle); the green bar beside the selected category is gone; clicking a category slides its page in from the left like Back does; an RGB toggle grays out (and disables) the color picker it overrides (Better Hitboxes, Block Outline, Better Crosshair). *Not tested yet:* by hand.

---

## Features

### PvP visuals

- [x] **1. Low fire** — slider for how low the first-person fire overlay sits. By default this does **not** change fire seen in the world; a separate toggle also applies it to in-world fire. Option to hide the overlay completely. *Not tested yet:* the toggle that also lowers in-world fire.
- [x] **Better Totem** (2 + 3 + 22 combined on 2026-12-17) — one module with three parts that each have a toggle: Animation (2, 3), Counter (22, HUD element) and **Auto Totem** (off by default, after Meteor Client): keeps a totem in the offhand. Smart mode only when you could die soon (health + absorption at or below the threshold, gliding, a fall that would take you below it, or end crystals within 12 blocks); Always mode all the time. Uses the same click as the F swap key, so it works on servers; skips creative, open containers, items on the cursor and locked slots; optional delay. *Not tested yet:* the fall and end crystal checks, Always mode, multiplayer.
- [x] **2. Totem animation size** — scale slider. Option to replace the totem with a 3D model using the player's own skin, or any player's skin (enter a username); the model faces you at the peak of the animation. With a player model, "Totem Item Too" (on by default) also draws the totem item as the player: in hand, in the inventory, dropped and in item frames. Option to hide the animation completely. *Not tested yet:* another player's skin (needs a username lookup).
- [x] **3. Totem animation position & duration** — sliders (part of the same Totem Animation module as 2). *Not tested yet:* position and duration sliders.
- [x] **4. Low shield** — slider for how low the held shield sits. *Not tested yet:* not compared side by side with vanilla.
- [x] **5. Hit color** — change the red damage flash: color picker or presets, plus strength.
- [x] **6. Held item position & scale** — move, rotate and resize first-person items, per hand. *Not tested yet:* position and rotation (scale was tested).
- [x] **9. Hide hand while zoomed / scoped** — part of Zoom (42); the hand is also hidden in freecam. (Built in Phase 3 together with zoom.)
- [x] **10. No pumpkin blur** — remove or fade the carved-pumpkin overlay.
- [x] **11. No powder snow overlay** *Not tested yet.*
- [x] **12. Less hurt camera shake** — vanilla already has *Damage Tilt* in Accessibility; link to that setting instead of duplicating it.
- [x] **13. Less view bobbing** — bobbing strength slider, option to bob only the hand. *Not tested yet.*
- [x] **14. Particle control** — per-type amount (crit, enchanted hit, totem, explosion, potion, block break). *Not tested yet.*
- [x] **15. Clear water & lava** — less underwater fog, clearer view in lava, optional overlay removal. *Not tested yet:* lava.
- [x] **16. Clearer potion effects** — less nausea wobble, lighter blindness/darkness. **Option to turn off negative-effect visuals entirely.** Links vanilla *Distortion Effects* and *Darkness Effect*. *Not tested yet.*
- [x] **17. End crystal tweaks** — scale, no bounce, no spin. *Not tested yet.*
- [x] **Short Sword** (extra) — squashes held swords to a set height (half by default), as PvP resource packs do.
- [x] **Better Hitboxes** (extra, 2026-12-17) — restyles the vanilla F3 + B hitboxes like Block Outline: color, thickness, RGB with speed. The blue look-direction arrow and the red eye-height line can each be hidden or recolored. *Not tested yet.*
- [x] **18. Damage tilt direction** — choose between vanilla (from the attacker) and classic fixed tilt. *Not tested yet.*

### PvP HUD

All HUD elements are positioned with the HUD editor (41).

- [x] **19. Armor durability HUD** — as number, percent or bar. *Not tested yet:* number and bar styles (percent was tested).
- [x] **20. Held item info** — durability and how many of the held item you have (arrows, pearls, totems…).
- [x] **21. Potion effect HUD** — big timers, warning when an effect is about to run out. Option to hide vanilla's effect icons. *Not tested yet:* the warning sound.
- [x] **22. Totem counter** — part of Better Totem since 2026-12-17.
- [x] **23. Ender pearl cooldown indicator**
- [x] **24. Shield disabled indicator** — shows when an axe disabled your shield and for how long. *Not tested yet:* a real axe hit (tested with a cooldown set directly).
- [x] **25. Attack cooldown indicator** — clearer custom indicator.
- [x] **26. CPS counter** — removed as its own module on 2026-12-16; Keystrokes already shows CPS.
- [x] **27. Keystrokes** *Not tested yet:* real key presses.
- [x] **28. Combo & reach display**
- [x] **29. Target info** — health and armor of the player you are fighting.
- [x] **30. Health indicators** — health above players/mobs. **Option to only show it when looking at the entity (in range).** *Not tested yet:* the number style.
- [x] **31. Low durability warning** — sound and/or message below a threshold.
- [x] **32. Ping & TPS display** *Not tested yet:* multiplayer TPS.

### General HUD

- [x] **33. Coordinates** — XYZ, facing, biome, Nether/Overworld conversion (only shown in those two dimensions); positions are hidden (facing stays) when the server turns on reducedDebugInfo, like F3.
- [x] **34. FPS display**
- [x] **35. Clock & day counter** — 12 or 24 hour, optional day number. **No** "night is coming" warning.
- [x] **36. Speed display** — m/s or km/h, optionally with vertical speed. Measures the vehicle when riding. *Not tested yet:* riding.
- [x] **37. Saturation & hunger preview** — saturation is a yellow overlay on the food icons (steady for what you have, pulsing for what the held food adds; no numbers since 2026-12-17), and a pulsing preview of what the held food will restore (uses the Hunger sprites while you have Hunger).
- [x] **38. Light level overlay** — marks where mobs can spawn (red = always, yellow = only at night) or shows the light number on every block; range setting. Rescans every half second, capped so it stays cheap.
- [x] **39. Seed Map** (replaces Chunk borders & slime chunks) — a Chunkbase-style map of any seed: biomes (surface, coloured like Chunkbase/Amidst) and structures for the Overworld, Nether and End, worked out with the game's own world generation in the background. In singleplayer it uses the running world (exact, also for data packs, flat and amplified worlds); on servers and the title screen you type the seed and it uses vanilla's default world generation. Sidebar to show or hide each structure type (with counts in view) and the layers (biomes, slime chunks, grid, waypoints); drag to move, scroll or double-click to zoom (eased), arrow keys/WASD, Space to centre on you; Go to X, Z box; spawn and player markers; hover for biome and coordinates; click a structure for Add Waypoint / Copy Coordinates. "Slime Chunks Underfoot" still outlines slime chunks on the ground around you. Opened from the module page or a key (unbound by default). Chunk border lines were dropped (vanilla F3+G draws them). Checked against vanilla's /locate in a fresh world: 17 of 18 nearest structures and 399 of 400 surface biome samples match. *Not tested yet:* by hand; entering a seed on a server.
- [x] **40. Better boss bars** — compact spacing and a scale slider.
- [x] **41. HUD editor** — drag and scale every HUD element. *Not tested yet:* dragging and scrolling by hand. (Built in Phase 2 with the PvP HUD.)
- [x] **Better Crosshair** (extra, 2026-12-17) — shapes: cross, dot, circle, T, X and brackets (a cross with a gap plus four corner brackets). Size, thickness and gap, optional center dot; color is vanilla's invert or a solid color (with RGB); optional outline with its own thickness, color and RGB. Live preview on the module page. Tested in game: brackets with a solid color and outline. *Not tested yet:* the other shapes, invert mode and RGB in game (they were only seen in the menu preview).

### Camera

- [x] **42. Zoom** — hold C (vanilla also uses C for saving a toolbar, both work). Scrolling changes the zoom level while zoomed; the level resets when you let go. Smooth zoom, optional cinematic camera and lower mouse sensitivity while zoomed.
- [x] **43. Freelook** — hold (or toggle) Left Alt to look around the player in third person without turning them.
- [x] **44. Fullbright** — Gamma mode (max brightness) or Night Vision mode. Works the same in multiplayer, at the player's own risk.
- [x] **45. FOV effects** — vanilla has *FOV Effects* in Accessibility; link to that setting instead of duplicating it. (Done: the slider in Camera is the vanilla option.)
- [x] **46 + 47. Third-person camera** — camera distance, no clipping into blocks, skip the front view with F5, shoulder offset. *Not tested yet:* the shoulder offset next to a wall (the side offset is not collision checked).
- [x] **48. Clouds & fog** — cloud height, less or no distance fog (water, lava and blindness fog are left alone).
- [x] **Glowing Ores** (extra, 2026-12-17) — the colored spots of ores glow at full brightness, so ores are easy to see in dark caves. Works without Continuity or any other mod: the glow textures are made at load time from whatever ore textures are loaded (so it also follows resource packs). Options for deepslate ores, nether ores (gold and quartz) and coal. **Vein Outline** draws a glowing border in the ore's color around each vein, joined across blocks of the same ore; it only shows when Connected Textures is on too. Toggling rebuilds chunks (no resource reload). **Light Level** (2026-12-18, default 7, off to 15): glowing ores light up the blocks around them, on the client only — a mixin raises the ore's emission in the client's block light engine (never the integrated server's), and the ores in loaded chunks are re-checked when the setting changes, chunks arrive or blocks change. **Spot detection fix** (2026-12-18): a pixel only glows if its color is not in the base stone/deepslate palette, and neutral grey rims are dropped for colorful ores, which removes the grey wash on copper, gold, lapis and the deepslate ores. For coloured ores, dull pixels (under 35% of the ore's strongest saturation and not bright highlights) don't glow either: the grey-teal shading around diamonds and the dark rims of emerald and redstone lit up more than the gems. **Sheen** (2026-12-18, default on): a second, animated glow texture (`_sheen`, 15 frames with an `.mcmeta`) where a bright diagonal band crosses the spots in 14 ticks after a 3–5 s rest that differs per ore kind; switching it only rebuilds chunks. The glow and outline sit 1/1024 and 2/1024 of a block off the face: 26.4 draws the cutout overlay with a different shader variant from the solid ore, so an overlay lying exactly on the face z-fought and mostly hid the glow (fixed 2026-12-18). Tested in game: stone ores at night, a 2x2 diamond vein outlined as one; deepslate gold, lapis and diamond in a dark room, head-on and at a grazing angle, with no flicker. *Not tested yet:* deepslate and nether ores, a resource pack's ores, Sodium (the block models go through Fabric's renderer API).
- [x] **Connected Textures** (extra, 2026-12-17) — glass, stained glass, tinted glass and (2026-12-18) glass panes and stained glass panes join into one sheet with a border only around the outside, like Continuity's default. Made at load time from the loaded glass textures. Each kind can be turned off. Tested in game: glass and blue stained glass walls. *Not tested yet:* tinted glass, a resource pack's glass. Sandstone and bookshelves are left to Continuity (below).
  - Panes use their glass's tiles and only connect on their sides, like Continuity's `faces=sides`. Faces are cut where the texture's middle lines cross them, so a pane's narrow arm and post faces each show the right part of the tile. The top/bottom edge strip between two identical stacked panes is skipped (vanilla draws it and it shows through the glass as a line). Tested in game: a clear wall, a light blue stained wall, a run joining the wall at a T, from the front, the side and above.
  - Tiles match Continuity's default glass pixel for pixel (checked offline: all 256 neighbor layouts for glass, tinted glass and five stained colors against Continuity's 47 tiles). Rule: removed top/bottom borders take the glass's most common inner color; removed side borders take the pixel just inside only where it continues a streak; corners keep the remaining border, or become fill when connected all round.
  - **Continuity hand-off** (2026-12-17): with Continuity installed, the built-in glass steps aside and the module switch drives Continuity's `connected_textures` option through reflection (it stays optional). Changes go both ways and only rebuild chunks. Without it, the module page has an **Install Continuity** button: it asks Modrinth for the newest Fabric build for this game version, checks the host, file name, size and SHA-512, and saves it to `mods/` (restart to load). Tested in game: the install flow on 26.4 shows "no build for 26.4 yet" (Modrinth only has up to 26.3). *Not tested yet:* the hand-off itself, which needs a Continuity build for 26.4; the reflection targets were checked against the 3.0.1+26.3 jar.
- [x] **Freecam** (extra) — F4 (vanilla's F3+F4 still works) toggles it. Works like spectator mode (2026-12-18): spectator flight physics (level with the ground, jump/sneak up and down, sprint doubles, 0.91/0.6 drag), no block overlay when the camera is inside a block and cave culling off there (so caves show), spectator lava and powder snow fog, and the player's water and fire overlays hidden. Scrolling changes the speed by 0.1× per step (shown above the hotbar, the hotbar slot doesn't change); it resets to the Speed setting when freecam is turned off. The player stands still and can't attack, use or pick blocks. Tested in game: flight distance, scroll 2.0× → 2.3× and back to 2.0× on toggle off, camera inside a stone wall showing the room behind it. *Not tested yet:* lava and powder snow fog, sprinting by hand.

### Inventory & items

- [x] **49. Shulker box preview** — contents in the tooltip, drawn with the vanilla shulker box texture and tinted for dyed boxes. Same for the **ender chest**, using a client-side cache of its contents saved when it was last opened (`config/imtweakin-data.json`, one entry per world or server). Options: require Shift, ender chest preview. Before the ender chest has been opened, its tooltip says to open it once.
- [x] **50. Map preview in tooltip** — the map drawn on the vanilla map background, with a scale slider.
- [x] **51. Inventory sorting** — sort key (default R, over the part to sort) and small sort buttons beside the container and the inventory. Merges stacks first, then sorts in creative-inventory order (or by name). Works on chests, barrels, shulker boxes, dispensers, droppers and hoppers; the hotbar and locked slots are left alone. Uses normal slot clicks, so it also works on servers.
- [x] **52. Mouse tweaks** — drag to gather the same item onto the cursor, scroll over a stack to move one item to the other side (down) or pull one back (up), shift-drag to shift-click every stack you drag over. Each tweak has its own option. In the player inventory, scrolling moves between the main inventory and the hotbar.
  - [x] **Bug fix (always on, no toggle):** after splitting a stack with right-click, placing the half with left-click and then shift-clicking it quickly, vanilla counted the two clicks as a shift + double-click and moved *every* stack of that item. Now a shift + double-click only counts if the first click was a shift-click too.
  - [x] **Bug fix (always on, no toggle, 2026-12-17):** after splitting a stack, placing the half and picking it straight back up, vanilla counted the two clicks as a double-click and picked up the *whole* stack. Now a double-click only gathers if you already hold an item, so only the half you placed comes back. Vanilla's normal gather double-click still works.
- [x] **53. Item & slot lock** — lock key (default K) over a slot toggles a lock (shown with the vanilla lock icon). Locked slots can't be dropped with Q or thrown out of the inventory; with "Prevent Moving" they can't be clicked, swapped or shift-clicked either. Locks are saved and are per slot, not per world.
- [x] **54. Durability bar colors** — custom full/empty colors (fading around the colour wheel the short way), Always Show for undamaged tools, and a special full colour for a list of items (elytra, mace and trident by default).
- [ ] ~~**55. Enchantment & repair cost in tooltips**~~ — removed 2026-12-18 at the user's request (was the Enchanting Info module).
- [x] **56. Food & potion info in tooltips** — hunger and saturation, and the effects of food like golden apples and suspicious stew (with chance and duration).
- [x] **57. Item pickup notifications** — "+20 Cobblestone" with the item's icon, merged per item, fading out; HUD element with duration and line options. Uses the server's pickup packet, so it works in multiplayer.
- [x] **58. Better hotbar** — the hotbar shows how many of a stackable item you have in the whole inventory when that is more than the stack.
- [x] **59. Container search** — a search box in container screens that dims every slot that doesn't match (name, item ID or enchantment).
- [x] **Recipe Lookup** (extra, 2026-12-17, after JEI/NEI) — a search bar centred in the gap between the inventory and the right edge of the screen (2026-12-18; margins shrink in a tight gap; only the sort buttons or effect column that are really shown are skipped, so it stays centred with the recipe book open) and other container screens (not creative), in the mod's style. Nothing else shows until you type; then matching items are listed under it. Click an item for every way to get it, right-click for what it is used in. The viewer looks like a vanilla screen: crafting (3x3 grid), furnace / blast furnace / smoker / campfire (with time and XP), stonecutter and smithing recipes, then "Other ways to get it" from the loot tables (block drops, mob drops, chests, brushing, fishing, bartering, hero of the village…). Clicking an ingredient shows its recipes (right-click: its uses), Backspace goes back, Esc or E returns to the inventory, pages flip with the arrows or the scroll wheel. In singleplayer it uses the world's own recipes and loot tables (data packs included); on servers it only knows vanilla's (the viewer says so). With potion effects showing, vanilla's effect list switches to its narrow icon-only layout to make room. Tested in game: search, gold nugget recipes (all 4 pages, loot sources), gold ingot uses, iron nugget. *Not tested yet:* clicking by hand, smithing and stonecutter pages, multiplayer.
- [x] **Dark Mode** (extra, 2026-12-17, after Default Dark Mode) — dark inventories and container screens, with light labels (option). Also the recipe book, advancements and toasts (each an option). Made at load time by darkening the loaded vanilla GUI textures; it sits just above vanilla, so any resource pack that changes the same textures wins. The module page always shows a warning about resource packs, and lists the packs that change GUI textures. Turning it on or off reloads resources once the menu is closed. Tested in game: inventory, recipe viewer. *Not tested yet:* other containers, recipe book, advancements, toasts, with a resource pack.
- [x] **60. Hotbar swap rows** — key (unbound by default) to swap the hotbar with the top, middle or bottom row, or Cycle: every row moves down one, so four presses bring everything back. Columns with a locked slot are skipped when "Prevent Moving" is on.
- *Not tested yet:* real mouse drags, scrolling and key presses by hand (the test called the same code with simulated mouse positions), the sort buttons on dispensers/hoppers, shulker boxes opened as containers, and multiplayer.

### Survival QoL

- [x] **61. Toggle sprint / sneak** — vanilla has these in Controls; link to those settings instead of duplicating them. (Done: the buttons in Survival are the vanilla options.)
- [x] **62. Auto-reconnect** — on the Disconnected screen: "Reconnect in N" with a Cancel button (delay and attempts are settings), or a plain Reconnect button once the attempts are used up. Only for servers (not singleplayer or Realms); the attempt count resets after 30 s connected. *Not tested yet:* a real server that comes back (tested with a server that isn't there: counts down, tries, fails, counts down again).
- [x] **63. Death coordinates** — a chat message "You died at x, y, z in <dimension>" and/or a red "Death" waypoint (replaced on each death).
- [x] **64. Waypoints** — B adds one where you stand, U opens the list (rename, 16 dye colors, show/hide, delete; also from the module's settings). Drawn with vanilla's gizmos: a beam, a box around the block and a label with the distance that stays readable when far away. Saved per world/server in `config/imtweakin-data.json`.
- [x] **65. Block outline** — color and thickness; the defaults are vanilla's. The high contrast outline (accessibility option) is left alone. The RGB toggle grays out the color picker (2026-12-17).
- [x] **66. Entity outlines** — the vanilla glowing outline on dropped items (white), players (team color), hostile mobs (red), passive mobs (green); each can be turned on separately. *Not tested yet:* players.
- [x] **67. Tool break protection** — mining and attacking do nothing while the held item has the set durability left or less (never more than its last quarter, so gold and wooden tools stay usable); the reason shows above the hotbar. Not in creative.
- [x] **68. Bow/crossbow swap fix** — removed on 2026-12-16 at the user's request. It fixed this: switching between two bows while drawing restarts the draw. Vanilla keeps drawing on the client while the server has stopped, so the arrow never fires.
- [x] **69. Block placement preview** — a see-through box where the held block would go, in the block's real shape (slabs, stairs etc.), only where it can be placed. Not shown when clicking would open a container.
- [x] **70. Beacon range display** — the box each beacon affects (its level × 10 + 10, full height), within 64 blocks.
- [x] **71. Container highlight** — chests, barrels, shulker boxes, ender chests, hoppers, dispensers and droppers within range, shown through walls. Rescanned once a second, not every frame.
- [x] **72. Unfocused window** — *pause* and *mute* are separate options (someone may only want mute). Mute lowers the master volume to the set level while the window is in the background. *Not tested yet:* unfocusing the window by hand (the test window stayed focused).
- [x] **73. Chat tweaks** — timestamps, longer history (100 → 500 by default, up to 2000), repeated messages stacked into one with a count (this is the anti-spam), and clicking a message copies it (links and commands in messages still work as before). **Player heads** (2026-12-17, on by default): the sender's face in front of their messages; signed chat uses the real sender, plain server messages use the first online player named in them (so "Steve joined the game" gets a head too). Tested in game: own chat message. *Not tested yet:* a server's formatted chat.
- [x] **Safe Walk** (extra) — two modes since 2026-12-17: Stop (the original: you can't walk off edges) and Sneak (sneaks for you near an edge and stops sneaking once you walk away).
- [x] **Sign Copy** (extra) — reworked on 2026-12-17: placed signs are written right away and the sign editor never opens. Copy Last Sign (on by default) uses the text of the last sign you wrote; with it off, a four-line template from the settings is used. With nothing to write (no last sign yet, or an empty template), the editor opens as usual. Right-clicking an existing blank sign also fills it in.
- [x] **Sound Blocker** (extra) — since 2026-12-17 sounds are picked from a searchable list of every sound (like the trade refresh enchantment picker). Old typed entries still work as partial matches.
- [x] **Item Physics** (extra) — items now tumble while they fly (from breaking blocks or dropping), then settle flat; Tumble slider for the spin speed (0 turns it off).
- [x] **75. Better F3** — vanilla's F3 screen is already split into entries you can turn on and off (Debug Options, F3 + F6), so this adds new entries there instead of a second debug screen: `slime_chunk` and `food_stats` (hunger and saturation). The module's settings have a button to open Debug Options.
- *Not tested yet:* Sodium, multiplayer.

### Automation

- [x] **77a. Auto replant** — replant crops automatically after harvesting. Works in multiplayer (client-side). Crops on farmland, nether wart and cocoa; seeds can be anywhere in the inventory. *Not tested yet:* cocoa, multiplayer.
- [x] **77b. Villager trade refresh** — automatically breaks and replaces the lectern until the wanted trade appears. Should work in multiplayer (client-side). Started/stopped with a key (unbound by default) while looking at the villager or lectern; uses an axe from the hotbar if there is one; about 1.5 s per reroll. *Not tested yet:* multiplayer.
- [x] **Auto Elytra** (extra) — fixed on 2026-12-17: it swapped on the first jump; now only a second jump in mid-air swaps the elytra in, like vanilla gliding.
- [x] **Autoclicker** (extra) — e.g. attack whenever the weapon is fully charged, or a fixed CPS. For AFK farms. Started/stopped with a key (unbound by default). Clicks go through the vanilla attack/use keys. *Not tested yet:* right-click mode.

---

## Notes & decisions

- 2026-12-15 — Fabric API added as the only dependency (it makes events, keybinds and HUD rendering much simpler).
- 2026-12-15 — Moved from Minecraft 26.3 to 26.4.
- Mod Menu is a compile-only dependency; the mod works without it.
- Features that already exist in vanilla (12, 45, 61, parts of 16) are shown in this mod's menu but change the vanilla setting itself, so there is only one source of truth.
- PvP preset only turns modules **on**; it does not turn off modules that aren't PvP-related. Use Vanilla first for a clean PvP-only setup.
- Phase 1 was tested in game (`runClient`) with a temporary script that opens every screen and takes screenshots: main menu, all 7 categories, module screens, color picker, Mod Menu, both presets, and config save/load across a restart. Clicking and typing were not tested by hand.
- 2026-12-16 — Hide hand while zoomed (9) moved to Phase 3 so it is built together with zoom; the HUD editor (41) was built in Phase 2 because the PvP HUD needs it.
- Combo (28) counts hits that the server confirms with a damage event. A hit during the target's invulnerability frames that only adds the extra damage gets no damage event (vanilla shows no hurt flash for it either), so it does not count.
- Phase 2 was tested in game with a temporary script in a flat test world: screenshots of every HUD element, the HUD editor (title screen and in world), hit color, totem animation (scaled and own skin), low fire vs vanilla, clear water, pumpkin overlay, durability warning, plus a log check that two hits give combo 2 and reach 2.28.
- 2026-12-16 — Phases are done in the order 6, 3, 4, 5 (Phase 6 was started first).
- Automation keys (autoclicker, trade refresh) are unbound by default so they can never start by accident; set them in Controls → Key Binds → I'm Tweakin.
- Phase 6 was tested in game with a temporary script: auto replant (mature wheat and nether wart replanted, young wheat left alone, seeds taken from the main inventory), autoclicker (5 full-strength hits in 3 s in When Ready mode; Fixed CPS), trade refresh (4 rerolls, then stopped on a matching book with the trade screen open).
- Phase 3 was tested in game with a temporary script in a flat test world: screenshots of every new HUD element, boss bars, the food preview and saturation, both light overlay modes, chunk borders and slime chunks, zoom (hand hidden), freelook, freecam, third person (distance and right shoulder), both fullbright modes, cloud height and the seed map; plus log checks for zoom easing, scroll zoom and reset, freelook not turning the player, freecam not moving the player, F5 skipping the front view, and fog distances at 100%, 50% and off.
- The new keys (zoom C, freelook Left Alt, freecam F4) share keys with vanilla actions; Minecraft allows that and both run. Change them in Controls if needed.
- Sodium: overlays (light level, chunk borders, slime chunks) are drawn through vanilla's gizmo system, and fog/lightmap/camera changes are small mixins, so nothing replaces a renderer. *Not tested yet* with Sodium installed.
- Phase 4 was tested in game with a temporary script in a flat test world: screenshots of the hotbar count and durability colors, the sword (max levels, repair cost), golden apple (food and effects), shulker box, map, ender chest (before and after opening) and elytra tooltips, sort buttons, the search box (by name and by enchantment), the lock icon and the pickup HUD; plus log checks for sorting the inventory and a chest, scroll transfer both ways, drag gathering, shift-drag, the split-stack fix, locked slots blocking Q and clicks, and hotbar cycling.
- Phase 5 was tested in game with a temporary script in a flat test world: screenshots of container highlights, entity outlines (item, cow, creeper), the placement preview, the block outline (red, 3×), the beacon range, waypoints (beam, box, label), the death message and death waypoint, the waypoint screen, the tool protection message, chat timestamps and "(x3)", "Copied to clipboard", the F3 entries, the Better F3 settings and the auto-reconnect countdown; plus log checks for the waypoint key, the death waypoint, mining and hitting being blocked (pickaxe damage unchanged), the bow draw restarting after a swap, more than 100 chat messages kept, and the clipboard holding the clicked message.
- Waypoints of singleplayer worlds are saved by folder name, so a new world with the same folder name as a deleted one gets its waypoints.
- Vanilla 26.4 quirk (left alone): shift + double-click only moves the other stacks if the first click didn't empty the slot, because the second click lands on an empty slot.
- 2026-12-16 — `icon.png` replaced with a real icon (switch-and-slider mark in the accent green), also used for the title screen button.
- 2026-12-16 — Chunk borders (39) replaced by the Seed Map. A seed typed into the old module, and its slime chunk toggle (if the module was on), are carried over once when the config loads.
- 2026-12-16 — Minecraft 26.4 reads input through SDL, so mouse buttons are numbered from 1 (left 1, middle 2, right 3), not GLFW's 0/1/2. Seed Map dragging and the CPS counters were fixed for this; use `InputConstants.MOUSE_BUTTON_*` or `isLeftMouse()`, never raw numbers.
- 2026-12-16 — Feedback round: Zoom absorbed Hide Hand (config v2 migrates it and moves old defaults: Low Fire 35%, Low Shield 45%, smooth zoom off, Only When Looking on, Lower World Fire on). Removed Hotbar Item Count, CPS module, Bow Swap Fix and the old F3 debug entries; added Better F3 (off = vanilla F3). Item locks follow the item, show on the hotbar and work in creative. Tested in game with a temporary in-process script: totem doll in an item frame, low fire (first person and world), health styles, third-person crosshair and shoulder aim, placement ghost (stairs, leaves), Better F3 styles, hotbar swap cycle (world and inventory screen, client and server agree), autoclicker When Ready and its HUD.
- 2026-12-16 — Default positions of attack, pearl and shield cooldown moved slightly apart (y 0.53 / 0.61 / 0.72) because the HUD chips make elements a little taller. Saved layouts keep their positions.
- 2026-12-17 — Feedback round: Totem Animation and Totem Counter merged into **Better Totem** with Auto Totem. Config migration: settings are copied from both old modules, the module is on if either was on, and each part's toggle keeps whether that old module was on (if only one was on, the other part starts off). Also Short Sword, the split-stack pickup fix, the yellow saturation overlay, item tumble, Safe Walk modes, Sign Copy without the editor, the Sound Blocker list and the Auto Elytra second-jump fix.
- These changes were tested in game with a temporary script: config migration, sound matching, the split pickup and vanilla's gather double-click, Auto Totem moving a totem at 4.5 hearts, Auto Elytra (no swap on the first jump, swap and glide on the second), Safe Walk Sneak stopping at the edge, Sign Copy (template, last sign, editor when there is nothing to write), item spin settling at 180° (flat) and 90° steps (blocks), plus screenshots of the food bar and the short sword. *Not tested yet:* the sound picker screen by hand, Safe Walk on stairs and slabs, Sign Copy on hanging signs and in multiplayer.
- 2026-12-17 — Audit fixes & HUD overhaul (config v3): Added **Server Compatibility Mode** (`ClickPacer` + configurable inventory click delay) for anticheat-safe pacing across sorting, hotbar swap, mouse tweaks, auto replenish, auto totem, auto elytra, autoclicker, villager refresh, auto replant, safe walk, and third-person shoulder aim. Fixed all P0/P1/P2 audit items (including inverted Hit Color alpha, Sign Text rendering, per-world Item Locks with bypass fixes, idle-aware GCD-quantized Anti-AFK, vanilla Shift+Double-Click restored while keeping both split-stack fixes, Auto Reconnect server capture, Auto Totem lava/TNT/creeper/anchor safety, right-click/offhand Tool Protection, real weather/time isolation for Riptide and clocks, Name Protect `EditBox` cursor safety, and Nether Light Overlay). Overhauled the HUD to a 9-point anchor layout with zero overlap when all modules are enabled, 5 HUD styles (including Unified Telemetry Bar), global HUD scale/margin/shadow/auto-hide, smoother animations, and an upgraded HUD Editor (exclusion zones, edge/hotbar/sibling snapping, arrow-key nudging, style switcher). Polished UI widgets (nanosecond `Anim`, sub-pixel rendering, inline slider numeric entry, banded ColorPicker, ContainerSearch above container with clear button, larger `TweakinScreen`, standardized American English). *Not tested yet:* in-game visual pass of all new HUD styles and multiplayer Server Compatibility pacing.
- 2026-12-17 — Textures made at load time: Dark Mode, Glowing Ores and Connected Textures add an in-memory resource pack right above vanilla (`RuntimePack`). Its images are computed from the textures that are loaded, so no textures from Mojang or other packs are shipped with the mod, and user resource packs still override it. Glowing Ores and Connected Textures always add their sprites (toggling only rebuilds chunks); Dark Mode needs a resource reload.
- 2026-12-17 — Inspirations credited, nothing copied: Default Dark Mode (CC BY-NC-SA 4.0), New Glowing Ores (CC BY-NC-SA 4.0) and Continuity (LGPL-3.0) were used as references for what to build; no code, textures or names from them are used. (The Continuity hand-off only calls Continuity's public config API when the user has installed it.)
- These changes were tested in game with a temporary script (OpenGL backend, 427x240 GUI): crosshair, chat heads, glowing ores with vein outlines, connected glass, dark inventory, the lookup panel (with and without potion effects) and the recipe viewer. Fixed while testing: the recipe arrow (26.4's furnace progress sprite has its own background, so the arrow now comes from the furnace screen texture) and the lookup overlapping the potion effect list.
- 2026-12-18 — Icons: Better Crosshair uses the vanilla crosshair sprite (new `Icon.guiSprite`), Recipe Lookup a crafting table, Dark Mode tinted glass, and Ambience is renamed **Custom Sky** with a light blue wool icon. Tested in game (427x240 and 854x480 GUI): ore light levels 7 / off / 15 measured next to the ores, ore textures with Glowing Ores on vs off in full light (no grey wash), freecam flight, scroll speed and reset, freecam inside a wall, the lookup panel with and without effects at GUI scale 2 and 1, and the HUD, Inventory and Camera menu pages.
- 2026-12-18 — Removed the Enchanting Info module (#55) at the user's request. Tested in game: the sheen animating on stone ores, diamond ore matching vanilla outside its gem pixels, the lookup centred with the recipe book open (with and without the sort button), and the Inventory menu without Enchanting Info.
- 2026-12-18 — Released 0.1.1.
