# I'm Tweakin

A client-side Fabric mod that bundles 80+ quality-of-life tweaks for Minecraft into one clean menu: PvP visuals, HUD elements, camera tools, inventory helpers, survival conveniences and light automation.

Every feature is off-switchable on its own, and a module that is turned off does nothing at all. Nothing is needed on the server: you can play on any server, and players without the mod can join a world you host.

![The HUD with several modules on](docs/screenshots/hud.png)

- **Minecraft:** 26.4
- **Loader:** Fabric (`fabric-loader` 0.20.1+)
- **Dependencies:** [Fabric API](https://modrinth.com/mod/fabric-api)
- **Optional:** [Mod Menu](https://modrinth.com/mod/modmenu) (adds a config button in the mods list)
- **Java:** 25

## Contents

- [Screenshots](#screenshots)
- [Installing](#installing)
- [Using the mod](#using-the-mod)
- [Multiplayer notes](#multiplayer-notes)
- [Keybinds](#keybinds)
- [Modules](#modules)
  - [PvP Visuals](#pvp-visuals) · [PvP HUD](#pvp-hud) · [HUD](#hud) · [Camera](#camera) · [Inventory](#inventory) · [Survival](#survival) · [Automation](#automation) · [General settings](#general-settings)
- [Development](#development)
- [License](#license)

## Screenshots

| | |
|---|---|
| ![All modules](docs/screenshots/menu_all.png) **The menu.** Every module, grouped by category, with a switch on each card. | ![Search](docs/screenshots/menu_search.png) **Search.** Just start typing anywhere in the menu. |
| ![Module settings](docs/screenshots/menu_module.png) **Module settings.** Each module has its own page of options. | ![HUD editor](docs/screenshots/hud_editor.png) **HUD editor.** Drag and scale every HUD element. |
| ![Totem doll](docs/screenshots/totem_doll.png) **Better Totem.** A 3D doll of your own skin replaces the totem, with a totem counter. | ![Container tools](docs/screenshots/container.png) **Inventory tools.** Container search, sort buttons and locked slots. |
| ![World overlays](docs/screenshots/world_overlays.png) **Waypoints, breadcrumbs and trajectories.** | ![Seed map](docs/screenshots/seed_map.png) **Seed Map.** Biomes and structures for your world's seed. |

## Installing

1. Install [Fabric Loader](https://fabricmc.net/use/) 0.20.1 or newer for Minecraft 26.4.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) in your `mods` folder.
3. Download `im-tweakin-0.1.0.jar` from the [Releases](https://github.com/YotGun/im-tweakin/releases) page and put it in your `mods` folder.
4. Optional: add [Mod Menu](https://modrinth.com/mod/modmenu).

The mod only needs to be installed on your client.

## Using the mod

- **Open the menu** with **Right Shift**, the I'm Tweakin button on the title screen or the pause menu, or the config button in Mod Menu.
- **Turn a module on or off** with the switch on its card. Click the card to open its settings.
- **Search** by typing anywhere in the menu (except inside a module's page), or click the search box.
- **Enabled** lists only the modules you have turned on.
- **Edit HUD** opens the HUD editor: drag elements to move them, and scroll over them to scale them.
- **Presets** (on the General page): *PvP Preset* turns on the PvP features marked **(PvP preset)** below, *Vanilla* turns every feature off while keeping your settings, and *Reset to Default* restores everything.
- Settings are saved to `config/imtweakin.json`.

## Multiplayer notes

- The mod is fully client-side. Players without it can join a world you host, and it changes nothing for them.
- Time Changer, Weather Changer, Ambience, Fullbright and the other visual tweaks only change what *you* see.
- Some servers do not allow certain features, such as automation (Autoclicker, Auto Fish, Anti AFK), Auto Totem, SOCD or Freecam. Check a server's rules before you turn them on. You are responsible for how you use them.

## Keybinds

All keys can be changed in **Options → Controls → Key Binds → I'm Tweakin**. Keys of modules that are turned off do nothing.

| Key | Default |
|---|---|
| Open I'm Tweakin Settings | `Right Shift` |
| Zoom | `C` |
| Freelook | `Left Alt` |
| Toggle Freecam | `F4` |
| Sort Inventory | `R` |
| Lock/Unlock Slot | `K` |
| Add Waypoint Here | `B` |
| Open Waypoints | `U` |
| Open Seed Map | unbound |
| Swap Hotbar Row | unbound |
| Clear Breadcrumbs | unbound |
| Start/Stop Trade Refresh | unbound |
| Start/Stop Autoclicker | unbound |

## Modules

Options are listed as they appear in each module's settings page, with their ranges and defaults. Modules marked **(PvP preset)** are turned on by the PvP preset; modules marked **(vanilla options)** are shortcuts to vanilla settings.

### PvP Visuals

#### Low Fire <sub>(PvP preset)</sub>

Lowers the fire overlay you see when you are burning.

| Option | Description |
|---|---|
| Lower By | How far down the fire overlay moves. Range 0% to 100%, default 35%. |
| Hide Overlay | Hides the first-person fire overlay completely. Default: off. |
| Lower World Fire | Also lowers the flames on burning players and mobs in the world, and on yourself in third person. Default: on. |


#### Better Totem <sub>(PvP preset)</sub>

Change the totem pop animation, count your totems on the HUD and keep a totem in your offhand automatically.

| Option | Description |
|---|---|
| **Animation** | |
| Change Animation | Use the settings below for the totem pop animation. Off keeps the vanilla animation. Default: on. |
| Size | Size of the animation. Range 10% to 200%, default 60%. |
| Hide Animation | Don't show the totem pop animation at all. Default: off. |
| Horizontal Position | Move the animation left or right. Range -100% to 100%, default 0%. |
| Vertical Position | Move the animation up or down. Range -100% to 100%, default 0%. |
| Duration | How long the animation plays, relative to vanilla. Range 25% to 200%, default 100%. |
| Model | Totem: the normal totem. My Skin: a 3D model of you. Player Skin: a 3D model of any player. Choices: Totem, My Skin, Player Skin. Default: Totem. |
| Player Name | Whose skin to use when the model is set to Player Skin. |
| Totem Item Too | Totems in your hand, inventory and item frames also look like the player. Default: on. |
| **Counter** | |
| Totem Counter | Shows how many totems of undying you have on the HUD. Move it with Edit Position. Default: on. |
| Show When Empty | Keep showing the counter when you have no totems. Default: off. |
| **Auto Totem** | |
| Auto Totem | Moves a totem from your inventory into your offhand, with the same click as the offhand swap key. Not in creative, and not while a chest or other container is open. Some servers don't allow this. Default: off. |
| When | Smart: only when you could die soon (the options below). Always: keep a totem in your offhand all the time. Choices: Smart, Always. Default: Smart. |
| Health | Hold a totem at this much health or less. Absorption hearts count, and so does the damage of a fall you are in. Range 0.5 hearts to 18 hearts, default 5 hearts. |
| While Gliding | Always hold a totem while flying with an elytra. Default: on. |
| Count Fall Damage | Take the damage of the fall you are in away from your health first, so a deadly fall triggers it. Default: on. |
| Near End Crystals | Always hold a totem with end crystals within 12 blocks. Default: on. |
| Delay | Ticks to wait after moving a totem before moving the next one (20 ticks = 1 second). Range 0 ticks to 10 ticks, default 0 ticks. |


#### Short Sword <sub>(PvP preset)</sub>

Makes swords in your hand shorter, like the short-sword PvP resource packs, so they block less of your view.

| Option | Description |
|---|---|
| Height | How short swords are drawn. Range 25% to 100%, default 50%. |


#### Low Shield <sub>(PvP preset)</sub>

Lowers the shield you are holding so it blocks less of your view.

| Option | Description |
|---|---|
| Lower By | How far down the shield moves. Range 0% to 100%, default 45%. |


#### Hit Color <sub>(PvP preset)</sub>

Changes the red flash on players and mobs when they take damage.

| Option | Description |
|---|---|
| Color | Opacity controls how strong the flash is. |


#### Hand View

Move, rotate and resize the items in your hands, and change how they animate.

| Option | Description |
|---|---|
| **Main Hand** | |
| X | Move the main hand item left or right. Range -1 to 1, default 0. |
| Y | Move the main hand item up or down. Range -1 to 1, default 0. |
| Z | Move the main hand item closer or further. Range -1 to 1, default 0. |
| Size | Size of the main hand item. Range 10% to 200%, default 100%. |
| Pitch | Tilt the main hand item forward or back. Range -180° to 180°, default 0°. |
| Yaw | Turn the main hand item. Range -180° to 180°, default 0°. |
| Roll | Roll the main hand item. Range -180° to 180°, default 0°. |
| **Offhand** | |
| X | Move the offhand item left or right. Range -1 to 1, default 0. |
| Y | Move the offhand item up or down. Range -1 to 1, default 0. |
| Z | Move the offhand item closer or further. Range -1 to 1, default 0. |
| Size | Size of the offhand item. Range 10% to 200%, default 100%. |
| Pitch | Tilt the offhand item forward or back. Range -180° to 180°, default 0°. |
| Yaw | Turn the offhand item. Range -180° to 180°, default 0°. |
| Roll | Roll the offhand item. Range -180° to 180°, default 0°. |
| **Animations** | |
| Swing Speed | How fast your own hand swings. Only the animation changes, not how fast you attack. Range 0.25× to 3×, default 1×. |
| No Equip Animation | Your hand stays up when you switch items or attack, instead of dipping down. Default: off. |


#### Damage Tilt

Choose which way the camera tilts when you take damage.

| Option | Description |
|---|---|
| Strength | How strongly the camera tilts when you are hurt. Vanilla option. |
| Direction | From Attacker: tilts away from where the hit came from (vanilla). Classic: always tilts the same way, like older versions. Choices: From Attacker, Classic. Default: Classic. |


#### View Bobbing

Tones down view bobbing instead of only turning it on or off.

| Option | Description |
|---|---|
| Strength | How much the view bobs while walking. Range off to 100%, default 50%. |
| Hand Only | Only your hand bobs. The camera stays still. Default: off. |


#### Particles <sub>(PvP preset)</sub>

Choose how many of each particle type are shown.

| Option | Description |
|---|---|
| Critical Hits | Amount of critical hit particles. Range off to 100%, default 50%. |
| Enchanted Hits | Amount of enchanted hit particles. Range off to 100%, default 50%. |
| Totem | Amount of totem particles. Range off to 100%, default 50%. |
| Explosions | Amount of explosion particles. Range off to 100%, default 50%. |
| Potion Effects | Amount of potion effect particles. Range off to 100%, default 50%. |
| Block Breaking | Amount of block breaking particles. Range off to 100%, default 100%. |


#### Clear Water & Lava <sub>(PvP preset)</sub>

See further underwater and in lava.

| Option | Description |
|---|---|
| Water Fog | How much of the fog under water to remove. Range off to 100%, default off. |
| Lava Fog | How much of the fog in lava to remove. Range off to 100%, default 25%. |
| Hide Water Overlay | Removes the texture drawn over the screen when your head is underwater. Default: on. |


#### Potion Visuals <sub>(PvP preset)</sub>

Makes negative effects like blindness and nausea easier to see through.

| Option | Description |
|---|---|
| Hide Negative Effects | Removes every visual effect of negative effects (blindness, darkness, nausea and more). Default: off. |
| Blindness Fog | How much of the blindness fog to keep. Range off to 100%, default 50%. |
| Distortion | Vanilla's distortion effects strength (nausea, nether portal). Vanilla option. |
| Darkness | Vanilla's darkness effect strength. Vanilla option. |


#### No Render <sub>(PvP preset)</sub>

Hide or fade things you don't want to see: overlays, parts of the HUD and clutter in the world. End crystals can be shrunk and calmed down too. Only changes what you see.

| Option | Description |
|---|---|
| **Overlays** | |
| Pumpkin Overlay | How visible the overlay is while wearing a carved pumpkin. Range off to 100%, default off. |
| Powder Snow Overlay | How visible the frozen overlay is while standing in powder snow. Range off to 100%, default off. |
| Hide Portal Overlay | Don't show the purple nether portal overlay. Default: off. |
| Hide Vignette | The darkening around the edges of the screen. Default: off. |
| **HUD** | |
| Hide Scoreboard | Don't show the sidebar scoreboard. Default: off. |
| Hide Held Item Name | The name that pops up above the hotbar when you switch items. Default: off. |
| **World** | |
| Hide Beacon Beams | Don't draw beacon beams. Default: off. |
| Hide Enchanting Table Book | Don't draw the book on enchanting tables. Default: off. |
| Hide Sign Text | Don't draw text on signs. Default: off. |
| Hide Spinning Spawner Mob | Don't draw the spinning mob inside spawners. Default: off. |
| Hide Falling Blocks | Don't draw falling sand, gravel and other falling blocks. Default: off. |
| Hide Fireworks | Don't draw firework rockets. Default: off. |
| Hide XP Orbs | Don't draw experience orbs. Default: off. |
| Hide Armor Stands | Don't draw armour stands. Default: off. |
| Hide Dead Mobs | Skips the death animation: mobs disappear as soon as they die. Default: off. |
| **End Crystals** | |
| Crystal Size | Size of end crystals. Range 25% to 150%, default 80%. |
| No Bounce | End crystals stop bobbing up and down. Default: on. |
| No Spin | End crystals stop spinning. Default: off. |


### PvP HUD

#### Armor HUD <sub>(PvP preset)</sub>

Shows your armor and how much durability it has left.

| Option | Description |
|---|---|
| Durability | How durability is shown next to each armour piece. Choices: Percent, Number, Bar. Default: Percent. |
| Layout | Stack the pieces vertically or in a row. Choices: Vertical, Horizontal. Default: Vertical. |


#### Held Item Info <sub>(PvP preset)</sub>

Shows the durability of the item in your hand and how many of it you have.

| Option | Description |
|---|---|
| Durability | Show the held item's durability. Default: on. |
| Item Count | Show how many of the held item you have. Default: on. |


#### Potion HUD <sub>(PvP preset)</sub>

Shows your effects with big timers.

| Option | Description |
|---|---|
| Warn Before End | How long before an effect runs out to warn you. 0s turns the warning off. Range 0 s to 30 s, default 5 s. |
| Warning Sound | Play a sound when an effect is about to run out. Default: on. |
| Hide Vanilla Icons | Hide vanilla's potion icons in the top right. Default: off. |


#### Pearl Cooldown <sub>(PvP preset)</sub>

Shows how long until you can throw an ender pearl again.

| Option | Description |
|---|---|
| Style | Show the cooldown as a number or a bar. Choices: Number, Bar. Default: Number. |


#### Shield Cooldown <sub>(PvP preset)</sub>

Shows when an axe has disabled your shield and for how long.

| Option | Description |
|---|---|
| Style | Show the cooldown as a number or a bar. Choices: Number, Bar. Default: Number. |


#### Attack Cooldown <sub>(PvP preset)</sub>

A clearer attack cooldown indicator.

| Option | Description |
|---|---|
| Style | Show the cooldown as a number or a bar. Choices: Number, Bar. Default: Bar. |
| Color | Colour of the indicator. |


#### Keystrokes

Shows which movement keys and mouse buttons you are pressing.

| Option | Description |
|---|---|
| Mouse Buttons | Show the mouse buttons. Default: on. |
| Space Bar | Show the space bar. Default: on. |
| CPS | Show clicks per second under the mouse buttons. Default: off. |


#### Combo & Reach <sub>(PvP preset)</sub>

Shows your hit combo and the distance of your last hit.

| Option | Description |
|---|---|
| Combo | Show your current hit combo. Default: on. |
| Reach | Show the distance of your last hit. Default: on. |
| Reset After | Reset the combo when you haven't hit for this long. Range 0.5 s to 10 s, default 3 s. |


#### Target Info <sub>(PvP preset)</sub>

Shows the health and armor of the player you are fighting.

| Option | Description |
|---|---|
| Armor | Show the target's armour. Default: on. |
| Hide After | Hide the panel after this long without hitting. Range 1 s to 30 s, default 5 s. |


#### Health Indicators

Shows health above players and mobs.

| Option | Description |
|---|---|
| Show For | Show health for players, mobs or both. Choices: Players, Mobs, All. Default: Players. |
| Style | Show health as hearts or a number. Choices: Hearts, Number. Default: Hearts. |
| Only When Looking | Only shows health for the player or mob under your crosshair, and never through blocks. Default: on. |
| Range | How far away health is shown. Range 4 blocks to 64 blocks, default 32 blocks. |


#### Durability Warning <sub>(PvP preset)</sub>

Warns you when your armor or tools are about to break.

| Option | Description |
|---|---|
| Warn Below | Warn when durability falls below this. Range 1% to 50%, default 10%. |
| Sound | Play a sound with the warning. Default: on. |
| Message | Show a warning message on screen. Default: on. |


#### Ping & TPS

Shows your ping and the server's ticks per second.

| Option | Description |
|---|---|
| Ping | Show your ping. Default: on. |
| TPS | Show the server's ticks per second. Default: on. |


### HUD

#### Coordinates

Shows your position on screen.

| Option | Description |
|---|---|
| Direction | Also show the direction you are facing. Default: on. |
| Biome | Also show the biome you are in. Default: off. |
| Nether Coordinates | Also shows the matching Nether coordinates (or Overworld ones when in the Nether). Default: on. |


#### FPS

Shows your frames per second.


#### Clock

Shows the in-game time.

| Option | Description |
|---|---|
| Day Counter | Also show the current day. Default: on. |
| Format | 24-hour or 12-hour time. Choices: 24-hour, 12-hour. Default: 24-hour. |


#### Speed

Shows how fast you are moving.

| Option | Description |
|---|---|
| Unit | Blocks per second or kilometres per hour. Choices: Blocks/s, km/h. Default: Blocks/s. |
| Include Vertical | Count up and down movement too. Default: off. |


#### Food Info

Shows your saturation and how much food you will get back from eating.

| Option | Description |
|---|---|
| Saturation | A yellow overlay on the food bar for your saturation. With food in your hand, the saturation it would add pulses. Default: on. |
| Food Preview | With food in your hand, the food bar pulses where eating it would fill up. Default: on. |


#### Light Overlay

Marks blocks where mobs can spawn. Red: mobs can spawn any time. Yellow: only at night. All Blocks shows the block light level of every floor instead.

| Option | Description |
|---|---|
| Range | How far around you blocks are marked. Range 4 blocks to 32 blocks, default 16 blocks. |
| Show | Mark only blocks where mobs can spawn, or every block. Choices: Spawnable, All Blocks. Default: Spawnable. |


#### Name Protect

Hide your own name, other players' names, or both, everywhere they show on your screen. Handy for recording and streaming. Only changes what you see.

| Option | Description |
|---|---|
| Hide My Name | Show something else instead of your own name. Default: on. |
| Show Me As | The name shown instead of yours. |
| Hide Other Players | Show every other player as a numbered name. Each player keeps the same number while you play. Default: off. |
| Show Others As | A number is added to the end, like "Player3". |


#### Better Tab List

Show more players in the tab list, ping in milliseconds, game modes and your own name highlighted.

| Option | Description |
|---|---|
| Max Players | How many players the tab list can show. Vanilla stops at 80. Range 20 to 500, default 200. |
| Rows Per Column | How many names fit in one column before a new column starts. Vanilla uses 20. Range 10 to 40, default 20. |
| Ping As Number | Show each player's ping in milliseconds instead of signal bars. Default: on. |
| Show Game Mode | Add [S], [C], [A] or [Sp] after each name. Default: off. |
| Highlight Yourself | Show your own name in a different colour. Default: on. |
| Your Name Colour | Colour of your own name in the tab list. |


#### Better Boss Bars

Smaller boss bars, identical bars stacked into one, and your own bar colour.

| Option | Description |
|---|---|
| Size | Size of the boss bars. Range 25% to 100%, default 75%. |
| Compact | Less space between boss bars. Default: on. |
| Stack Identical Bars | Bars with the same name and colour show once, with a count like "x2". Default: on. |
| Bar Colour | Draw every boss bar in this colour. Default keeps each bar's own colour. Choices: Default, Pink, Blue, Red, Green, Yellow, Purple, White. Default: Default. |


### Camera

#### Zoom

Hold `C` to zoom in. Scroll while zoomed to change how far.

**Keys:** Zoom (`C`)

| Option | Description |
|---|---|
| Zoom | How far to zoom in. Range 1.5× to 10×, default 4×. |
| Scroll to Adjust | Scroll while zoomed to zoom further in or out. Resets when you stop zooming. Default: on. |
| Keep cm/360 | Moving the mouse turns you the same distance zoomed or not, so your aim muscle memory stays the same. Default: off. |
| Zoomed Sensitivity | Mouse speed while zoomed. It already slows down with the zoom so aiming feels the same; raise this to turn faster. Range 25% to 300%, default 100%. |
| Hide Hand | Hides your hand and held items while zoomed in. Default: on. |
| Smooth Camera | Smooth camera movement while zoomed, like the spyglass. Default: off. |


#### Freelook

Hold `Left Alt` to look around in third person without turning your player.

**Keys:** Freelook (`Left Alt`)

| Option | Description |
|---|---|
| Key Mode | Hold the key, or press it once to toggle. Choices: Hold, Toggle. Default: Hold. |


#### Freecam

Press `F4` to fly the camera away from your player. Your player stands still, and you cannot hit or use things until you press it again.

**Keys:** Toggle Freecam (`F4`)

| Option | Description |
|---|---|
| Speed | How fast the free camera flies. Range 0.1× to 5×, default 1×. |


#### Fullbright

See clearly in the dark.

| Option | Description |
|---|---|
| Mode | Raise gamma, or act like night vision. Choices: Gamma, Night Vision. Default: Gamma. |


#### FOV Effects <sub>(vanilla options)</sub>

Shortcut to vanilla's FOV effects slider (how much sprinting and speed effects change your field of view).

| Option | Description |
|---|---|
| FOV Effects | Vanilla's FOV effects strength. Vanilla option. |


#### Third Person

Camera distance, shoulder offset and other third-person tweaks.

**Keys:** Toggle Perspective (vanilla key)

| Option | Description |
|---|---|
| Distance | How far the third person camera is from you. Range 1 blocks to 16 blocks, default 4 blocks. |
| Shoulder Offset | Move the camera over your shoulder. Range -2 blocks to 2 blocks, default 0 blocks. |
| No Wall Clipping | Stops the camera from moving closer when there is a wall behind you. Default: on. |
| Skip Front View | F5 only switches between first person and the back view. Default: on. |
| Crosshair | Shows the crosshair in the back view. With a shoulder offset you hit whatever is in the middle of the screen. Default: on. |


#### Ambience

Change the sky, fog and cloud colours, cloud height and distance fog. Only changes what you see.

| Option | Description |
|---|---|
| Cloud Height | Height of the clouds. Range 64 to 384, default 192. |
| Distance Fog | How much fog there is far away and at the edge of your render distance. 100% is vanilla. Range off to 100%, default off. |
| Clouds | Vanilla's clouds option. Vanilla option. |
| **Colours** | |
| Custom Sky Colour | Use your own sky colour. Default: off. |
| Sky Colour | Colour of the sky. |
| Custom Fog Colour | Use your own fog colour. Default: off. |
| Fog Colour | Colour of the fog. |
| Custom Cloud Colour | Use your own cloud colour. Default: off. |
| Cloud Colour | Colour of the clouds. |


#### Time Changer

Show a different time of day. Client side only: the real time on the server does not change, so mobs, crops and beds still follow it.

| Option | Description |
|---|---|
| Time | Ticks into the day. 0 is sunrise, 6000 noon, 12000 sunset and 18000 midnight. Range 0 to 23900, default 6000. |


#### Weather Changer

Show clear skies, rain or a storm. Client side only: the real weather on the server does not change, so it still affects mobs, crops and fishing.

| Option | Description |
|---|---|
| Weather | The weather you see. Choices: Clear, Rain, Thunder. Default: Clear. |


#### Item Physics

Dropped items tumble through the air and lie on the ground instead of floating and spinning. Only changes how they look.

| Option | Description |
|---|---|
| Tumble | How fast items tumble while they fly, from a broken block or when dropped or thrown. Off: they fall flat without turning. Range off to 200%, default 100%. |


### Inventory

#### Shulker Box Preview

Shows what is inside shulker boxes and other container items when you hover over them.

| Option | Description |
|---|---|
| Require Shift | Only show the contents while Shift is held. Default: off. |
| Ender Chest | Also shows the contents of your ender chest, remembered from the last time you opened it. Default: on. |


#### Map Preview

Shows the map when you hover over a filled map.

| Option | Description |
|---|---|
| Size | Size of the map preview. Range 50% to 200%, default 100%. |
| Require Shift | Only shows the map while you hold Shift. Default: off. |


#### Inventory Sorting

Sort your inventory and containers with the buttons beside them, or press `R`. Sorts the part under the mouse. The hotbar and locked slots are left alone.

**Keys:** Sort Inventory (`R`)

| Option | Description |
|---|---|
| Order | How items are sorted. Choices: Creative Order, Name, Stack Size, Item ID, Rarity. Default: Creative Order. |
| Sort Buttons | Show sort buttons on inventory and container screens. Default: on. |


#### Mouse Tweaks

Faster ways to move items with the mouse.

| Option | Description |
|---|---|
| Drag to Gather | Pick up a stack, keep the button held and drag over stacks of the same item to gather them. Default: on. |
| Scroll to Transfer | Scroll down over a stack to move one item to the other side, scroll up to pull one in. Default: on. |
| Shift-Drag | Shift-click a stack and keep the button held: every stack you drag over is shift-clicked too. Default: on. |


#### Item Lock

Hover a slot and press `K` to lock it, so its item can't be dropped by accident. The lock stays with the item when you move it.

**Keys:** Lock/Unlock Slot (`K`)

| Option | Description |
|---|---|
| Prevent Dropping | Locked items can't be dropped. Default: on. |
| Prevent Moving | Locked slots can't be clicked, shift-clicked, swapped or sorted either. Default: off. |


#### Durability Info

Shows durability in item tooltips and changes the colors of durability bars.

| Option | Description |
|---|---|
| **Durability Info** | |
| Show in Tooltip | Adds the durability left to the tooltip of tools, weapons and armor. Default: on. |
| Always Show | Show the bar on tools and armor that aren't damaged yet. Default: off. |
| **Colors** | |
| Full Color | Bar colour when the item is undamaged. |
| Empty Color | Bar colour when the item is almost broken. |
| Special Item Colors | Give the items in the list below their own full color. Default: on. |
| Special Items | Item IDs, separated by commas. |
| Special Full Color | Bar colour for full items with special durability. |


#### Enchanting Info

Shows the anvil repair cost and enchantment levels in item tooltips.

| Option | Description |
|---|---|
| Repair Cost | The base cost in levels of the next anvil use. It turns red when the anvil would say Too Expensive. Default: on. |
| Max Levels | Show enchantment levels in tooltips. Default: on. |


#### Food & Potion Info

Shows how much food restores and the effects of eating it in item tooltips.

| Option | Description |
|---|---|
| Food | Show hunger and saturation on food tooltips. Default: on. |
| Effects | Effects of food like golden apples and suspicious stew (vanilla already lists potion effects). Default: on. |


#### Pickup Notifications

Shows the items you pick up.

| Option | Description |
|---|---|
| Duration | How long each notification stays. Range 1 s to 10 s, default 3 s. |
| Max Lines | Most notifications shown at once. Range 1 to 10, default 5. |


#### Container Search

Adds a search box to chests, barrels, shulker boxes, dispensers and hoppers. Items that don't match, and empty slots, are darkened.


#### Hotbar Swap

Swap your hotbar with an inventory row, while playing or with a container open. Swap key: its key (unbound by default).

**Keys:** Swap Hotbar Row (`unbound`)

| Option | Description |
|---|---|
| Row | Cycle Rows moves every row down by one, so four presses get back to the start. Choices: Cycle Rows, Top Row, Middle Row, Bottom Row. Default: Cycle Rows. |


### Survival

#### Toggle Sprint & Sneak <sub>(vanilla options)</sub>

Shortcut to vanilla's toggle sprint and toggle sneak options.

**Keys:** Sprint (vanilla key), Sneak (vanilla key)

| Option | Description |
|---|---|
| Sprint | Vanilla's toggle sprint option. Vanilla option. |
| Sneak | Vanilla's toggle sneak option. Vanilla option. |


#### Auto Reconnect

Reconnects to the server after you get disconnected.

| Option | Description |
|---|---|
| Delay | Time between attempts. Range 3 s to 60 s, default 5 s. |
| Attempts | How many times to try before giving up. Range 1 to 20, default 5. |


#### Death Coordinates

Tells you where you died and marks it with a waypoint.

| Option | Description |
|---|---|
| Chat Message | Send your death coordinates to your own chat. Default: on. |
| Waypoint | Add a waypoint where you died. Default: on. |


#### Waypoints

Mark places and see them in the world. Add one with `B`, manage them with `U`.

**Keys:** Add Waypoint Here (`B`), Open Waypoints (`U`)

| Option | Description |
|---|---|
| Show Distance | Show the distance to each waypoint. Default: on. |
| Beam | Draw a beam at each waypoint. Default: on. |


#### Seed Map

Biomes, structures and slime chunks of any seed on one map, like Chunkbase.

**Keys:** Open Seed Map (`unbound`)

| Option | Description |
|---|---|
| Server Seed | The seed for the map and slime chunks on servers and the title screen. Singleplayer worlds use their own seed. |
| Slime Chunks Underfoot | Outlines slime chunks on the ground around you in the Overworld. Default: off. |


#### Block Outline

Change the outline of the block you are looking at.

| Option | Description |
|---|---|
| Color | Colour of the outline (when RGB is off). |
| Thickness | Width of the outline. Range 0.5× to 5×, default 1×. |
| RGB | Cycles the outline through the rainbow. Default: off. |
| RGB Speed | How fast the rainbow colour cycles. Range 0.1× to 5×, default 1×. |


#### Entity Outlines

Makes items, players or mobs glow so they are easy to spot.

| Option | Description |
|---|---|
| Dropped Items | Outline dropped items. Default: on. |
| Players | Outline other players. Default: off. |
| Hostile Mobs | Outline hostile mobs. Default: off. |
| Passive Mobs | Outline passive mobs. Default: off. |


#### Tool Protection

Stops you from mining or attacking with a tool that is about to break. Creative mode is not affected.

| Option | Description |
|---|---|
| Durability Left | Stop using a tool when this much durability is left. Range 1 to 50, default 5. |


#### Placement Preview

Shows a see-through copy of the block you are holding where it will go, facing the way it will be placed.

| Option | Description |
|---|---|
| Opacity | How see-through the preview is. Range 10% to 100%, default 40%. |


#### Beacon Range

Shows the area each beacon near you affects.

| Option | Description |
|---|---|
| Color | Colour of the range box. |


#### Container Highlight

Highlights chests, barrels, shulker boxes, hoppers and other containers near you, even through walls.

| Option | Description |
|---|---|
| Range | How far away containers are highlighted. Range 4 blocks to 32 blocks, default 16 blocks. |
| Color | Colour of the highlight. |


#### Mute When Unfocused

Lowers the game volume while the window is in the background.

| Option | Description |
|---|---|
| Volume | Volume while the window isn't focused. Range off to 100%, default off. |


#### Better Chat

Timestamps, a longer history, repeated messages stacked into one, click to copy, a chat background colour, and keeping unsent text.

| Option | Description |
|---|---|
| Timestamps | Show the time before each message. Default: on. |
| History | How many chat messages are kept. Range 100 to 2000, default 500. |
| Stack Repeats | Shows repeated messages once with a count, like (x3). Default: on. |
| Copy on Click | Click a chat message to copy it. Default: on. |
| Tab-Complete Coordinates | In commands, Tab fills in your position as numbers instead of ~ ~ ~ when you aren't looking at a block. Default: on. |
| Persistent Chat | Keeps what you were typing when you close the chat, so it is still there next time. This is the vanilla Save Chat Drafts option. Vanilla option. |
| **Background** | |
| Background Color | Colour of the chat background. |
| Background Opacity | The vanilla Text Background Opacity option. Vanilla option. |


#### Better F3

Choose what the F3 debug screen shows and how it looks. While this is off, F3 is vanilla's.

| Option | Description |
|---|---|
| Layout | Both sides like vanilla, or everything in one column on the left or right. Choices: Both Sides, Left, Right. Default: Both Sides. |
| Style | Modern puts each group on a rounded panel with a coloured title. Minimal drops the backgrounds and uses shadowed text. Choices: Vanilla, Modern, Minimal. Default: Modern. |
| **Show** | |
| Top Lines | The version and FPS lines at the very top. Default: on. |
| Position | Coordinates, facing, chunk and biome. Default: on. |
| Looking At | The block, fluid and entity under your crosshair. Default: on. |
| Light | Show the light level line. Default: on. |
| Performance | Memory, CPU, graphics card and chunk rendering. Default: on. |
| World Generation | Heightmaps, noise and mob spawn counts. Default: off. |
| Other | Anything else, including lines added by other mods. Default: on. |
| Help Text | The "F3 + Q for help" line. Default: off. |
| **Extra Info** | |
| Slime Chunk | Whether you are standing in a slime chunk (needs the seed, as in the Seed Map). Default: on. |
| Food | Your food level, saturation and exhaustion. Default: on. |
| Always Show F3 Cursor | Show the coloured F3 axis cursor instead of the normal crosshair, even with F3 closed. Default: off. |


#### Safe Walk

Stops you walking off the edge of a block.

| Option | Description |
|---|---|
| Mode | Stop: you stop at the edge like sneaking does, but at full speed. Sneak: you sneak automatically at the edge, and stop sneaking when you walk away from it. Choices: Stop, Sneak. Default: Stop. |


#### No Axe Strip

Right-clicking logs, wood, copper or waxed blocks with an axe does nothing, so you can't strip or scrape them by accident.

| Option | Description |
|---|---|
| Allow While Sneaking | Sneak and right-click to strip or scrape on purpose. Default: on. |


#### Sign Copy

Signs are written as you place them, without the sign editor, so they place like any other block. If there is nothing to write yet, the editor opens as usual.

| Option | Description |
|---|---|
| Copy Last Sign | Write the text of the last sign you wrote by hand. Off: write the template below. Default: on. |
| **Template** | |
| Line 1 | Line 1 of the template, used when Copy Last Sign is off. |
| Line 2 | Line 2 of the template, used when Copy Last Sign is off. |
| Line 3 | Line 3 of the template, used when Copy Last Sign is off. |
| Line 4 | Line 4 of the template, used when Copy Last Sign is off. |


#### SOCD / Snap Tap

When you hold left and right (or forward and back) together, the key you pressed last wins instead of you stopping. Some servers don't allow this.


#### Sound Blocker

Never play the sounds you pick.

| Option | Description |
|---|---|
| Sounds | Pick the sounds to block from the list. Type to search, click a sound to pick or unpick it. |


#### Breadcrumbs

Draws a line along the path you walked, so you can find your way back. Set a key for Clear Breadcrumbs in the controls to clear it.

**Keys:** Clear Breadcrumbs (`unbound`)

| Option | Description |
|---|---|
| Point Spacing | How far you move before a new point is added. Range 0.25 blocks to 5 blocks, default 1 blocks. |
| Colour | Colour of the trail. |
| **Clear Crumbs** | |
| When You Die | Clear the trail when you die. Default: on. |
| When You Change Dimension | Clear the trail when you go to another dimension. Default: on. |
| When You Leave The World | Clear the trail when you leave the world or server. Default: on. |


#### Trajectories

Shows where an arrow, trident, crossbow shot or thrown item would fly and what it would hit. Bows and tridents show it while you draw them.

| Option | Description |
|---|---|
| Path Colour | Colour of the predicted path. |
| Hit Colour | Colour of the box where it lands or hits. |


### Automation

#### Auto Replant

Replants crops right after you harvest them, using seeds from your inventory.

| Option | Description |
|---|---|
| Only Fully Grown | Only replants after breaking fully grown crops. Default: on. |


#### Villager Trade Refresh

Breaks and replaces a librarian's lectern until it offers the enchanted book you want. Look at the villager or its lectern and press the start/stop key (its key (unbound by default)). Only works for villagers nobody has traded with.

**Keys:** Start/Stop Trade Refresh (`unbound`)

| Option | Description |
|---|---|
| Enchantment | The enchanted book to look for. Only enchantments librarians can sell are listed. Scroll over it to go through the list quickly. |
| Max Level Only | Only stop for the highest level of the enchantment. Default: on. |
| Max Price | Most emeralds you are willing to pay for the book. Range 5 to 64, default 64. |


#### Autoclicker

Clicks for you, for example to attack whenever your weapon is fully charged. Start/stop key: its key (unbound by default).

**Keys:** Start/Stop Autoclicker (`unbound`)

| Option | Description |
|---|---|
| Mode | When Ready: attacks as soon as your attack is fully charged. Fixed CPS: clicks at a set speed. Choices: When Ready, Fixed CPS. Default: When Ready. |
| Button | Which mouse button to click. Choices: Left, Right. Default: Left. |
| Clicks Per Second | Clicks per second in Fixed CPS mode. Range 1 to 20, default 10. |


#### Auto Replenish

Refills a hotbar or offhand stack from your inventory when it runs low or runs out.

| Option | Description |
|---|---|
| Refill Below | Top up a stack once it has fewer items than this. Range 1 to 63, default 8. |
| Offhand | Refill the offhand too, like totems or torches. Default: on. |
| Unstackable Items | When a tool or other single item breaks or runs out, put another of the same one in its place. Default: off. |


#### Auto Tool

Switches to the best tool in your hotbar when you start breaking a block. Never picks a tool that is about to break.

| Option | Description |
|---|---|
| Switch Back | Go back to the item you were holding when you stop breaking. Default: on. |
| Not While Sneaking | Sneak to break with whatever you are holding. Default: off. |


#### Auto Elytra

Press jump in mid-air to swap your chestplate for an elytra from your inventory and start gliding.

| Option | Description |
|---|---|
| Swap Back On Landing | Put your chestplate back on when you land. Default: on. |


#### Auto Respawn

Respawns you after you die. Does nothing in hardcore.

| Option | Description |
|---|---|
| Delay | How long to wait on the death screen before respawning. Range 0 s to 5 s, default 1 s. |


#### Anti AFK

Does something every so often so servers don't kick you for being idle.

| Option | Description |
|---|---|
| Every | How often to act. Range 5 s to 300 s, default 30 s. |
| Jump | Jump once each time. Default: on. |
| Turn | Look a little left, then back right the next time. Default: off. |
| Sneak | Sneak briefly each time. Default: off. |


#### Auto Fish

Reels in when a fish bites, then casts again.

| Option | Description |
|---|---|
| Cast Again | Cast the rod again after reeling in a catch. Default: on. |
| Cast Again After | How long to wait before casting again. Range 0.25 s to 5 s, default 1 s. |


### General settings

How the menu and the HUD look.

| Option | Description |
|---|---|
| Accent Color | Used for switches, highlights and HUD bars. |
| HUD Backgrounds | Puts HUD elements on dark rounded backgrounds. Off: plain text with a shadow, like vanilla. Default: on. |
| Background Opacity | Opacity of the HUD element backgrounds. Range 10% to 100%, default 55%. |
| Title Screen Button | A button for this menu next to Language on the title screen. Default: on. |
| Pause Menu Button | A button for this menu in the pause menu. Default: on. |
| Animations | Smooth fades and movement in the menus and the HUD. Default: on. |



## Development

Requires JDK 25.

```sh
./gradlew build          # builds the mod jar into build/libs/
./gradlew runClient      # launches a dev Minecraft client with the mod
./gradlew runServer      # launches a dev dedicated server
./gradlew genSources     # decompiles Minecraft sources for browsing in your IDE
```

Open the folder in IntelliJ IDEA (recommended, with the Minecraft Development plugin) or VS Code and import it as a Gradle project.

### Layout

- `src/main/` — common code (runs on client and server), mixins in `dev.yotgun.imtweakin.mixin`
- `src/client/` — client-only code, mixins in `dev.yotgun.imtweakin.client.mixin`

Use Fabric API events and helpers where they exist; fall back to Mixins for anything Fabric API doesn't cover.

## License

Licensed under the [GNU General Public License v3.0](LICENSE).
