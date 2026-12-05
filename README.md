# AntoOdin
Simple odin addon for more features I wanted

Built for Minecraft 26.3 with Odin 0.4.1. The last build for Minecraft 26.2 (Odin 0.3.6) is 0.3.7-r9.

<details>
<summary><b>Anto</b></summary>

**Wardrobe Hotkeys (A)**
 - Supports Equipment Wardrobe
 - Auto close after use
 - Play sound on equip

**Queue Loadout**
 - Auto equip loadout 1-12 on keybind (opens /loadouts)

**CPS Display**
 - Displays cps for left, right, or both

**Mimic Chest Highlight**
 - Highlights the mimic chest (trapped chest) in F6/F7 during clear, until the mimic is killed

**Fast Leap** (experimental)
 - Left click a Spirit Leap or Infinileap to open the leap menu and leap to a set teammate after a humanized delay (works with any leap menu)
 - Per-class targets for each phase (door opener in clear, then Maxor through the first M7 dragon; defaults follow common party finder leaps), class letter A/B/M/H/T or player name
 - `/ao fastleap` opens the editor; with two of a class, the first alive one in leap order is picked; hover a phase name to see when it's active (its chat line or timing)
 - During S# leaps once per section (`@melody` = whoever opened melody first, `@melody/T` adds a fallback; once melody is far enough along (Melody Threshold, Skip Done Melody) it leaps to the fallback, or with none moves on), then the section's EE2/EE3/Core/Recore target; a blank During S# leaps straight to that target
 - `@incore` (meant for Recore) leaps to the first alive teammate inside the F7/M7 core after it opens; `@incore/M` falls back to the mage. Recore defaults to it
 - Presets for all classes at once: HEE3 (Healer does EE3, the defaults) and TEE3 (Tank does EE3), plus your own saved presets
 - Testing: Dry Run setting, `/ao fastleap phase <phase>`, `next`, `clear`, `melody <name> [clicks]`

**Diana Auto Warp**
 - Auto warp to next location after digging burrow
 - ! Requires SkyHanni's Burrow Guess

**Minion Helper**
 - Claim minion keybind and auto close
 - Click item to auto place in fuel

**Loadout Hotkeys (A)**
 - Equip slot 1-12
 - Next and Previous page
 - Auto close after use, per-slot Keep Open
 - Play sound on equip

**Level Colors**
 - Custom colors for SkyBlock level prefixes in chat, tab, nametags and lore, edit with `/ao levelcolors`
 - Add ranges past 480 or recolor prestiges
 - Bracket color, solid/gradient/per-character digit colors

**Unfocused Tweaks**
 - Lower game sounds while tabbed out (PM sound stays normal)
 - Skip world rendering, FPS limit, no vanilla FPS reduction while tabbed out

**Calendar Date**
 - Real date and time of SkyBlock calendar events
 - Fear Mongerer arrival and Jerry's Workshop opening

**Experiment Solver**
 - Chronomatron and Ultrasequencer: marks next slots, blocks wrong clicks
 - Superpairs: remembers rewards, highlights pairs and powerups

**Corpse Highlight**
 - Highlights Lapis, Tungsten, Umber and Vanguard corpses in Glacite Mineshafts
 - Hides opened ones, optional see-through-walls, tracer and type/distance label
 - Each type can be turned off

**Dungeon Splits**
 - Splits HUD with tick time and boss entry split
 - Current Split HUD, optionally only in boss and per F7/M7 phase
 - Chat message after each split with PB comparison
 - Projected run time from recent runs
 - Time lost to lag

**Waypoint Placer**
 - Right click blocks to add/remove Odin waypoints (Allow Edits on), sneak to set a label
 - Uses Odin's areas: islands, F6/F7 boss phases, Kuudra tiers
 - Color presets with cycle keybind, editor HUD

**Inventory Buttons**
 - Command buttons around your inventory (and chests), place with `/ao buttons`
 - Icon from an item id, player head (`skull:<texture hash>`) or your held item
 - Five styles: Raised, Slot, Dark, Flat, Clear

**Item Customizer**
 - `/ao customize` on held item: name (& codes and `&#RRGGBB` hex colors), glint, model, leather dye
 - Model is an item id or `skull:<texture hash>`
 - Name shortcuts: `**` for ✪, `*1` to `*5` for master stars
 - Only you see it, saved per item UUID

**Highlight Trash**
 - Highlights junk M7 chest books in your inventory in the Dungeon Hub

**Auto Tip**
 - Runs /tipall every 1000 s (adjustable)
 - Optionally hides the reply

**Dungeon Map (A)**
 - Map in [Devonian](https://github.com/Synnerz/devonian)'s style, from Odin's map data
 - Hidden rooms (darkened), doors read from the world
 - Names and checkmarks in any installed font (`/ao mapfont`), player heads outlined in their class color, names while holding a leap

**Death Bow Swap**
 - M7 Storm as Archer: after shooting Death Bow, swaps to a hotbar slot then queues a loadout
 - Separate delays for each, once per run
 - ! Requires Queue Loadout

**Blood Rush Waypoints**
 - Master mode blood rush: your class's mob boxes per room, numbered in kill order, with your stack
 - Plan picked by the door you came in through, role by class (Archer/Mage) or override
 - Show on All Classes: general clear guide after the blood door opens, or all run
 - Miniboss rooms show every box, chat line tells the door and box count
 - Boxes hide once the room is cleared

**Fixes**
 - *Double Use Fix*
   - Stops Blaze Daggers and fishing rods activating twice on a block
 - *Disconnect Fix*
   - Stops corrupted entity data (Tarantula slayer) from disconnecting you
 - *Item Count Fix*
   - Item counts on unstackable items in menus
 - *Door Fix*
   - Fixes iron door rotations in F7 P3 section 3
 - *Mod Hider*
   - Stops servers detecting mods through translation keys in signs and anvils
 - *Escrow Fix* (from OdinClient)
   - Reopens the AH or BZ after escrow closes it

**Sounds**
 - *Mono Audio* (from NoammAddons)
   - All game audio through a single channel
 - *Mute Magic Find* (in the Dungeon Sounds dropdown)
   - Mutes the Magic Find drop jingle in dungeons
 - *Quiet Ice Fill* (in the Dungeon Sounds dropdown)
   - Plays only one ice break sound when many Ice Fill blocks break at once
 - *Sound Manager* (from NoammAddons)
   - Per-sound volume 0-200%, open with `/ao sounds`
   - Recent tab shows last played pitch

**Auto GFS**
 - *Pearl Refill*
   - Auto refill pearls after set amount
 - *Auto GFS* (from OdinClient)
   - Refills pearls, jerries, superbooms and leaps from sacks on dungeon start or a timer
   - Gets an Architect's First Draft when you fail a puzzle
 - *Kuudra Auto GFS*
   - Get TAP/TWAP after build

**Relics**
 - *Relic Utils*
   - Blocks placing an M7 relic at the wrong cauldron or anvil
   - Blocks right clicking the SkyBlock menu for 2s (adjustable) after placing a relic
 - *Relic Spawn Timer* (from NoammAddons)
   - Countdown to the M7 relic spawn after Necron dies, in your class color

**Shoot Timer**
 - *Storm* (idea from blade-addons)
   - Purple/yellow last breath: 3s countdown ending 11s (adjustable ±1s, +0.5 recommended) after Storm's lightning line, then SHOOT!; light pink by default, Archer only by default
 - *Necron*
   - Red 4s countdown (server ticks) from Necron's first line in F7/M7, then SHOOT!

**Clear Blocks**
 - *I Hate Doors* (from NoammAddons)
   - Entrance, wither and blood doors render as colored glass
   - Render only, door stays solid
 - *Fuck Diorite* (from OdinClient)
   - Storm pillars as glass, pillar colored, one color or random
   - Render only

**Camera (A)**
 - *Camera Tweaks* (from NoammAddons)
   - Custom FOV, Slowness FOV change, Full Bright, no Blindness or Nausea
 - *Camera Helper* (from OdinClient)
   - Camera clip and custom third person distance
 - *Time Changer* (from NoammAddons)
   - Sky and fog drawn at a fixed time of day: presets, real time, or a custom tick

**Garden**
 - *Aloe Highlight*
   - Highlights aloe by growth stage in the Garden
 - *Jellybean Hider*
   - Hides the Magic Jellybean mutation in the Garden
   - Only renders blocks that can still be broken
   - Configurable hide Y level

**Leap Extras**
 - *Leap Menu Extras* (from NoammAddons)
   - Tints dead players (red) and teammates inside the F7/M7 core (green), rings the last wither door opener in Odin's Leap Menu
   - Hides teammates you just leaped onto
   - Map Leap: Dungeon Map (A) in the leap menu, click a teammate to leap (optionally after blood door opens)
   - Map Leap Names: teammate names on the leap map, with or without the map's own name setting
   - HUD Map: keeps Odin's leap tiles and makes Dungeon Map (A) clickable at its HUD spot, drawn above the tiles; Center Mouse starts the cursor at the map's center
 - *Leap Counter* (from NoammAddons)
   - HUD of teammates at your F7 P3 spot, title and sound when all are there

**Alerts**
 - *Shadow Assassin Notify*
   - Movable alert and SkyHanni's beep when a Shadow Assassin is about to teleport to you
   - Ignores the F3/M3 boss, which also uses the world border
 - *Dupe Class Alert*
   - Title, sound and chat when teammates share a class at run start
   - Optional party chat message
 - *Freeze Display* (from NoammAddons)
   - How long the server has been frozen past a threshold

**Chat**
 - *Chat Rules*
   - Per-message rules, edit with `/ao chatrules`
   - Match by equals, contains, starts/ends with or regex
   - Filter by dungeon class and island
   - Show title, play sound, hide message, or run a command (other mods' too) after a delay
   - Regex titles can show capture groups (`$1 [$2/$3]`)
   - Import NoFrills rules with `/ao chatrules import`
   - Pre-defined rules (old Chat Filter) that only hide spam, toggle on/off
 - *Command Tooltip*
   - Shows the command a chat message runs on hover

**Guards**
 - *Pane Click Guard*
   - Ignores clicks on blank glass panes, nothing sent to the server
   - Terminals and experiment games are left alone
 - *Drop Guard*
   - Block dropping items outside GUIs during F7/M7 terminals and 3 seconds after the core opens
   - Hold override keybind to drop anyway
 - *Terminal Click Limit*
   - Holds back terminal clicks Hypixel would ignore (over 5 in 500 ms), also when holding Q
   - Needs Odin's Terminal Solver

**Cosmetic Disabler**
 - Turns off custom names, sizes and emblems from other mods, each with its own toggle
 - Odin dev names (also saves ~3.6% of render thread) and sizes
 - skies-starred's donor names, emblems and sizes (Detexturify's kontext), if installed

</details>

<details>
<summary><b>Noamm</b></summary>

Ported from [NoammAddons](https://github.com/Noamm9/NoammAddons) by Noamm9 (CC0-1.0), rebuilt on Odin. Own "Noamm" category.

**Auction Price Input**
 - Text box instead of the auction price sign
 - Undercut mode subtracts from lowest BIN
 - Enter confirms Create and Confirm menus

**Hidden Mobs**
 - Reveals invisible Shadow Assassins, Fels and stealthy blood mobs

**Gate Highlight**
 - Highlights your F7 P3 gate until destroyed

**Snappy Tappy**
 - Last pressed of two opposing movement keys wins

**Explosive Shot**
 - Explosive Shot damage per enemy

**Maxor's Crystals**
 - F7 P1 crystal respawn timer, placement time with PB, unplaced alert

**Item Tooltip**
 - Lowest BIN, bazaar and NPC sell prices, whole stack with unit price
 - Item creation date and age
 - SkyBlock item ID

**Damage Splash**
 - Shortens damage numbers (1.2m), keeps crit colors

**Lava To Water**
 - Lava as see-through water, no lava fog
 - Everywhere, or only Catacombs, Kuudra and Crimson Isle

**No AOTV Paths**
 - No shovel sound or ghost path block when right-clicking grass or dirt with the Aspect of the Void

**Custom Scoreboard**
 - Restyled scoreboard, optionally hides server ID

**Dragon Extras**
 - M7 dragon aim marker, arrows-hit count per dragon
 - Needs Odin's Wither Dragons

**Rejoin Timer**
 - How long ago you were kicked from SkyBlock

**Party Finder Extras**
 - Level requirement and missing classes on party heads
 - Member stats (Cata level, secrets, MP, S+ PB) in the tooltip

</details>

<details>
<summary><b>OdinClient</b></summary>

From skies-starred's [OdinClient](https://github.com/skies-starred/OdinClient) (BSD 3-Clause), no longer maintained, updated to current Odin and MC. Own "OdinClient" category.

**Auto Experiments**
 - First click Delay
 - Auto close Ultrasequencer one early
 - Auto start Ultrasequencer

**Door Highlight**
 - Wither/blood door and key highlight with depth check (replaces Odin's)
 - Line to Door: line to the next closed wither door, then blood door
 - Highlight Other Doors: boxes normal doors in their own color, current room or all

**Auto Clicker**
 - Left/right click at a set CPS while holding a keybind, or Terminator only
 - Item whitelist (empty hand too), manage with `/ao ac`
 - Optional per-item key (`/ao ac add right RMB`)

**Trajectories**
 - Pearl and bow (Terminator too) paths, impact boxes, hit entities
 - Archer Rapid Fire path while the ult is active, alongside the bow or pearl line
 - Separate colors for bows, pearls and Rapid Fire

**Highlight (C)**
 - Starred dungeon mobs colored by type (Starred, Chunky, Fels, Miniboss, Shadow Assassin, Skeleton Master), each with its own toggle
 - ESP and tracer for F7 withers (Goldor tracer in P3), dungeon bats and mobs from `/ao highlight`
 - Render as Filled, Outline, Filled Outline or Glow (Minecraft's glow outline, always through walls)
 - Hide non-starred names and Teammate Class Glow (replaces Odin's Highlight)

**Spirit Bear (C)**
 - Odin's Spirit Bear HUD plus highlight and tracer (replaces Odin's)

**Livid Solver (C)**
 - Odin's Livid Solver plus ESP and tracer (replaces Odin's)

**Secret Hitboxes**
 - Full block or 1.8 hitboxes for levers, buttons, skulls and chests in dungeons

**Ghosts**
 - Shows invisible Dwarven Mines ghosts, hides their powered layer

</details>

<details>
<summary><b>Commands</b></summary>

`/ao trackmutation start|stop <jellybean|thunderling|aloe|devourer>`
 - Logs crop collections, on stop copies gained collection and NPC profit to clipboard
 - Starting while a tracker is running asks you to run the command again within 10s to override it

`/ao best [floor]`
 - Sums your PB splits into a theoretical best run (current floor, else M7)

`/ao mapfont <name>`
 - Dungeon Map (A) font, any installed font (e.g. `ComicSansMS`) or `Minecraft`

`/ao sounds`
 - Opens Sound Manager

`/ao dev soundlog [phrase]`
 - Debug: prints every played sound to chat (id, pitch, volume); run again with no phrase to turn it off
 - With a phrase (spaces allowed, case ignored), prints only the sounds within 1 s of a chat line containing it

`/ao waypoints`
 - Opens Odin's waypoint manager (import/export)
 - `color <RRGGBBAA>` sets the next waypoint's color

`/ao dwp preset [name|number]`
 - Presets for Odin's Dungeon Waypoints: type, color, fill, depth, block size/size and an optional title
 - No argument lists them; a name or list number applies one
 - `add <name> [text]` saves the current next-waypoint settings (same name overwrites), `delete <name|number>` removes one

`/ao ac add left|right [key]`, `/ao ac remove left|right`, `/ao ac clear left|right|all`, `/ao ac list`
 - Auto Clicker whitelist for the held item

`/ao highlight add <name> [#RRGGBB]`, `/ao highlight remove <name>`, `/ao highlight clear|list`
 - Mobs Highlight (C) draws

`/ao calc <type> ...`
 - `cata <start> <end>`, `skill <start> <end>`: XP between levels
 - `pet <tier> <start> <end>`: pet XP, legendary up to 200
 - `drop <base %> [magic find] [amount]`: drop chance with linear magic find (0.27.3); `amount` is the stack size of a 100% drop, for extra sets
 - `coin <gems> <coins> [cookie price]`: coins per gem vs booster cookies
 - `usd <coins> <cookie price>`: rough USD value
 - `tax <price>`: auction fees
 - Amounts accept k/m/b (`1.5m`)

</details>

<details>
<summary><b>Planned</b></summary>

**Dungeons Auto GFS**
 - Get 2 TWAP after lightning
 - Get 2 TWAP after terminals
 - Get 6 TWAP after goldor
 - Get 6 TWAP on dragon spawn

**Warp Cooldown**
 - Mineshaft warp cooldown

**Auto Gloomlock**
 - When low mana
 - When low health

</details>
