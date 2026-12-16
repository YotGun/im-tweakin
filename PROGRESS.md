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
- [x] Menus look like Minecraft's own options screens (vanilla widgets, layout, sounds, text).
- [x] Resource-pack friendly: only vanilla widget sprites, the vanilla font and translatable text (lang file), so packs that restyle the GUI or font also restyle this mod.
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
- [x] Vanilla look: tooltip background, heart and effect sprites, item bar colors and the vanilla font, so resource packs restyle the HUD as well
- Tested in game with a temporary script (flat test world, screenshots and log checks), not by hand. Clicking and dragging in the HUD editor, and real mouse clicks for CPS, were not tested.

---

## Features

### PvP visuals

- [x] **1. Low fire** — slider for how low the first-person fire overlay sits. By default this does **not** change fire seen in the world; a separate toggle also applies it to in-world fire. Option to hide the overlay completely. *Not tested yet:* the toggle that also lowers in-world fire.
- [x] **2. Totem animation size** — scale slider. Option to replace the totem with a 3D model using the player's own skin, or any player's skin (enter a username). Option to hide the animation completely. *Not tested yet:* another player's skin (needs a username lookup).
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
- [x] **18. Damage tilt direction** — choose between vanilla (from the attacker) and classic fixed tilt. *Not tested yet.*

### PvP HUD

All HUD elements are positioned with the HUD editor (41).

- [x] **19. Armor durability HUD** — as number, percent or bar. *Not tested yet:* number and bar styles (percent was tested).
- [x] **20. Held item info** — durability and how many of the held item you have (arrows, pearls, totems…).
- [x] **21. Potion effect HUD** — big timers, warning when an effect is about to run out. Option to hide vanilla's effect icons. *Not tested yet:* the warning sound.
- [x] **22. Totem counter**
- [x] **23. Ender pearl cooldown indicator**
- [x] **24. Shield disabled indicator** — shows when an axe disabled your shield and for how long. *Not tested yet:* a real axe hit (tested with a cooldown set directly).
- [x] **25. Attack cooldown indicator** — clearer custom indicator.
- [x] **26. CPS counter** *Not tested yet:* real mouse clicks.
- [x] **27. Keystrokes** *Not tested yet:* real key presses.
- [x] **28. Combo & reach display**
- [x] **29. Target info** — health and armor of the player you are fighting.
- [x] **30. Health indicators** — health above players/mobs. **Option to only show it when looking at the entity (in range).** *Not tested yet:* the number style.
- [x] **31. Low durability warning** — sound and/or message below a threshold.
- [x] **32. Ping & TPS display** *Not tested yet:* multiplayer TPS.

### General HUD

- [x] **33. Coordinates** — XYZ, facing, biome, Nether/Overworld conversion (only shown in those two dimensions).
- [x] **34. FPS display**
- [x] **35. Clock & day counter** — 12 or 24 hour, optional day number. **No** "night is coming" warning.
- [x] **36. Speed display** — m/s or km/h, optionally with vertical speed. Measures the vehicle when riding. *Not tested yet:* riding.
- [x] **37. Saturation & hunger preview** — gold saturation overlay on the food bar, and a pulsing preview of what the held food will restore (uses the Hunger sprites while you have Hunger).
- [x] **38. Light level overlay** — marks where mobs can spawn (red = always, yellow = only at night) or shows the light number on every block; range setting. Rescans every half second, capped so it stays cheap.
- [x] **39. Chunk borders & slime chunks** — chunk borders (uses vanilla's own renderer; skipped while F3+G is on), slime chunks highlighted on the ground. In singleplayer the world seed is used automatically; in multiplayer you enter the seed. **Built-in seed map**: "Slime Chunk Map" screen (drag to pan, scroll to zoom, hover for chunk info), opened from the module screen or a key (unbound by default). *Not tested yet:* entering a seed in multiplayer; dragging and scrolling the map by hand.
- [x] **40. Better boss bars** — compact spacing and a scale slider.
- [x] **41. HUD editor** — drag and scale every HUD element. *Not tested yet:* dragging and scrolling by hand. (Built in Phase 2 with the PvP HUD.)

### Camera

- [x] **42. Zoom** — hold C (vanilla also uses C for saving a toolbar, both work). Scrolling changes the zoom level while zoomed; the level resets when you let go. Smooth zoom, optional cinematic camera and lower mouse sensitivity while zoomed.
- [x] **43. Freelook** — hold (or toggle) Left Alt to look around the player in third person without turning them.
- [x] **44. Fullbright** — Gamma mode (max brightness) or Night Vision mode. Works the same in multiplayer, at the player's own risk.
- [x] **45. FOV effects** — vanilla has *FOV Effects* in Accessibility; link to that setting instead of duplicating it. (Done: the slider in Camera is the vanilla option.)
- [x] **46 + 47. Third-person camera** — camera distance, no clipping into blocks, skip the front view with F5, shoulder offset. *Not tested yet:* the shoulder offset next to a wall (the side offset is not collision checked).
- [x] **48. Clouds & fog** — cloud height, less or no distance fog (water, lava and blindness fog are left alone).
- [x] **Freecam** (extra) — F4 (vanilla's F3+F4 still works) toggles it. Fly with the movement keys, sprint to go faster; the player stands still and can't attack, use or pick blocks. *Not tested yet:* the speed setting and sprinting.

### Inventory & items

- [x] **49. Shulker box preview** — contents in the tooltip, drawn with the vanilla shulker box texture and tinted for dyed boxes. Same for the **ender chest**, using a client-side cache of its contents saved when it was last opened (`config/imtweakin-data.json`, one entry per world or server). Options: require Shift, ender chest preview. Before the ender chest has been opened, its tooltip says to open it once.
- [x] **50. Map preview in tooltip** — the map drawn on the vanilla map background, with a scale slider.
- [x] **51. Inventory sorting** — sort key (default R, over the part to sort) and small sort buttons beside the container and the inventory. Merges stacks first, then sorts in creative-inventory order (or by name). Works on chests, barrels, shulker boxes, dispensers, droppers and hoppers; the hotbar and locked slots are left alone. Uses normal slot clicks, so it also works on servers.
- [x] **52. Mouse tweaks** — drag to gather the same item onto the cursor, scroll over a stack to move one item to the other side (down) or pull one back (up), shift-drag to shift-click every stack you drag over. Each tweak has its own option. In the player inventory, scrolling moves between the main inventory and the hotbar.
  - [x] **Bug fix (always on, no toggle):** after splitting a stack with right-click, placing the half with left-click and then shift-clicking it quickly, vanilla counted the two clicks as a shift + double-click and moved *every* stack of that item. Now a shift + double-click only counts if the first click was a shift-click too.
- [x] **53. Item & slot lock** — lock key (default K) over a slot toggles a lock (shown with the vanilla lock icon). Locked slots can't be dropped with Q or thrown out of the inventory; with "Prevent Moving" they can't be clicked, swapped or shift-clicked either. Locks are saved and are per slot, not per world.
- [x] **54. Durability bar colors** — custom full/empty colors (fading around the colour wheel the short way), Always Show for undamaged tools, and a special full colour for a list of items (elytra, mace and trident by default).
- [x] **55. Enchantment & repair cost in tooltips** — "Sharpness III / V" and the anvil repair cost (red when it would be "Too Expensive!").
- [x] **56. Food & potion info in tooltips** — hunger and saturation, and the effects of food like golden apples and suspicious stew (with chance and duration).
- [x] **57. Item pickup notifications** — "+20 Cobblestone" with the item's icon, merged per item, fading out; HUD element with duration and line options. Uses the server's pickup packet, so it works in multiplayer.
- [x] **58. Better hotbar** — the hotbar shows how many of a stackable item you have in the whole inventory when that is more than the stack.
- [x] **59. Container search** — a search box in container screens that dims every slot that doesn't match (name, item ID or enchantment).
- [x] **60. Hotbar swap rows** — key (unbound by default) to swap the hotbar with the top, middle or bottom row, or Cycle: every row moves down one, so four presses bring everything back. Columns with a locked slot are skipped when "Prevent Moving" is on.
- *Not tested yet:* real mouse drags, scrolling and key presses by hand (the test called the same code with simulated mouse positions), the sort buttons on dispensers/hoppers, shulker boxes opened as containers, and multiplayer.

### Survival QoL

- [x] **61. Toggle sprint / sneak** — vanilla has these in Controls; link to those settings instead of duplicating them. (Done: the buttons in Survival are the vanilla options.)
- [x] **62. Auto-reconnect** — on the Disconnected screen: "Reconnect in N" with a Cancel button (delay and attempts are settings), or a plain Reconnect button once the attempts are used up. Only for servers (not singleplayer or Realms); the attempt count resets after 30 s connected. *Not tested yet:* a real server that comes back (tested with a server that isn't there: counts down, tries, fails, counts down again).
- [x] **63. Death coordinates** — a chat message "You died at x, y, z in <dimension>" and/or a red "Death" waypoint (replaced on each death).
- [x] **64. Waypoints** — B adds one where you stand, U opens the list (rename, 16 dye colors, show/hide, delete; also from the module's settings). Drawn with vanilla's gizmos: a beam, a box around the block and a label with the distance that stays readable when far away. Saved per world/server in `config/imtweakin-data.json`.
- [x] **65. Block outline** — color and thickness; the defaults are vanilla's. The high contrast outline (accessibility option) is left alone.
- [x] **66. Entity outlines** — the vanilla glowing outline on dropped items (white), players (team color), hostile mobs (red), passive mobs (green); each can be turned on separately. *Not tested yet:* players.
- [x] **67. Tool break protection** — mining and attacking do nothing while the held item has the set durability left or less; the reason shows above the hotbar. Not in creative.
- [x] **68. Bow/crossbow swap fix** — switching between two bows while drawing restarts the draw. Vanilla keeps drawing on the client while the server has stopped, so the arrow never fires.
- [x] **69. Block placement preview** — a see-through box where the held block would go, in the block's real shape (slabs, stairs etc.), only where it can be placed. Not shown when clicking would open a container.
- [x] **70. Beacon range display** — the box each beacon affects (its level × 10 + 10, full height), within 64 blocks.
- [x] **71. Container highlight** — chests, barrels, shulker boxes, ender chests, hoppers, dispensers and droppers within range, shown through walls. Rescanned once a second, not every frame.
- [x] **72. Unfocused window** — *pause* and *mute* are separate options (someone may only want mute). Mute lowers the master volume to the set level while the window is in the background. *Not tested yet:* unfocusing the window by hand (the test window stayed focused).
- [x] **73. Chat tweaks** — timestamps, longer history (100 → 500 by default, up to 2000), repeated messages stacked into one with a count (this is the anti-spam), and clicking a message copies it (links and commands in messages still work as before).
- [x] **75. Better F3** — vanilla's F3 screen is already split into entries you can turn on and off (Debug Options, F3 + F6), so this adds new entries there instead of a second debug screen: `slime_chunk` and `food_stats` (hunger and saturation). The module's settings have a button to open Debug Options.
- *Not tested yet:* Sodium, multiplayer.

### Automation

- [x] **77a. Auto replant** — replant crops automatically after harvesting. Works in multiplayer (client-side). Crops on farmland, nether wart and cocoa; seeds can be anywhere in the inventory. *Not tested yet:* cocoa, multiplayer.
- [x] **77b. Villager trade refresh** — automatically breaks and replaces the lectern until the wanted trade appears. Should work in multiplayer (client-side). Started/stopped with a key (unbound by default) while looking at the villager or lectern; uses an axe from the hotbar if there is one; about 1.5 s per reroll. *Not tested yet:* multiplayer.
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
- TODO: `icon.png` is still the template's "Mod ID" placeholder. Needs a real icon.
