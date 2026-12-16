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
| 3 | General HUD (33–40), Camera (42–48, freecam) and hide hand while zoomed (9) | Not started |
| 4 | Inventory & items (49–60), including the split-stack shift-click bug fix | Not started |
| 5 | Survival QoL (61–75) | Not started |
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
- [~] **9. Hide hand while zoomed / scoped** *Moved to Phase 3 so it is built together with zoom (42).*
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

- [~] **33. Coordinates** — XYZ, facing, biome, Nether/Overworld conversion.
- [~] **34. FPS display**
- [~] **35. Clock & day counter** — **no** "night is coming" warning.
- [~] **36. Speed display**
- [~] **37. Saturation & hunger preview**
- [~] **38. Light level overlay**
- [~] **39. Chunk borders & slime chunks** — enter a world seed for multiplayer, or a fully built-in seed map ("built-in Chunkbase").
- [~] **40. Better boss bars** — compact / scalable.
- [x] **41. HUD editor** — drag and scale every HUD element. *Not tested yet:* dragging and scrolling by hand. (Built in Phase 2 with the PvP HUD.)

### Camera

- [~] **42. Zoom** — scrolling changes the zoom level while zoomed; the level resets when you let go.
- [~] **43. Freelook**
- [~] **44. Fullbright**
- [x] **45. FOV effects** — vanilla has *FOV Effects* in Accessibility; link to that setting instead of duplicating it. (Done: the slider in Camera is the vanilla option.)
- [~] **46 + 47. Third-person camera** — camera distance, no clipping into blocks, skip the front view, shoulder offset.
- [~] **48. Clouds & fog** — cloud height, less fog.
- [~] **Freecam** (extra) — fly the camera away from the player.

### Inventory & items

- [~] **49. Shulker box preview** — contents in the tooltip. Same for the **ender chest**, using a client-side cache of its contents seen when it was last opened.
- [~] **50. Map preview in tooltip**
- [~] **51. Inventory sorting**
- [~] **52. Mouse tweaks** — drag to move stacks, scroll to transfer, shift-drag. Each tweak has its own option.
  - [ ] **Bug fix (always on, no toggle):** after splitting a stack with right-click, placing the half with left-click and then shift-clicking quickly, *both* stacks get moved instead of only the clicked one. Investigate (likely the double-click "collect/move all" logic) and fix.
- [~] **53. Item & slot lock** — prevent dropping/throwing chosen items.
- [~] **54. Durability bar colors** — custom colors, always visible, special colors for selected items.
- [~] **55. Enchantment & repair cost in tooltips**
- [~] **56. Food & potion info in tooltips**
- [~] **57. Item pickup notifications**
- [~] **58. Better hotbar** — how many of the held item are left in the inventory.
- [~] **59. Container search**
- [~] **60. Hotbar swap rows** — key to swap the hotbar with an inventory row.

### Survival QoL

- [x] **61. Toggle sprint / sneak** — vanilla has these in Controls; link to those settings instead of duplicating them. (Done: the buttons in Survival are the vanilla options.)
- [~] **62. Auto-reconnect**
- [~] **63. Death coordinates**
- [~] **64. Waypoints**
- [~] **65. Block outline** — color and thickness.
- [~] **66. Entity outlines** — dropped items, players, mobs.
- [~] **67. Tool break protection**
- [~] **68. Bow/crossbow swap fix**
- [~] **69. Block placement preview**
- [~] **70. Beacon range display**
- [~] **71. Container highlight**
- [~] **72. Unfocused window** — *pause* and *mute* are separate options (someone may only want mute).
- [~] **73. Chat tweaks** — timestamps, longer history, stack repeated messages, anti-spam, copy on click.
- [~] **75. Better F3** — check what vanilla's debug-entry options already cover first.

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
- TODO: `icon.png` is still the template's "Mod ID" placeholder. Needs a real icon.
