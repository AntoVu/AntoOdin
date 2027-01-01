# AntoOdin
Simple odin addon for more features I wanted

Built for Minecraft 26.3 with Odin 0.4.2. Open AntoOdin's settings with `/ao` (Odin's `/od` only shows Odin's own modules). The AntoOdin GUI module also sets a system font for both Click GUIs, which stays sharp at fractional Click GUI Sizes. The last build for Minecraft 26.2 (Odin 0.3.6) is 0.3.7-r9.

<details>
<summary><b>Dungeon</b></summary>

**Dungeon Map (A)**
 - Map in [Devonian](https://github.com/Synnerz/devonian)'s style
 - Shows hidden rooms, any installed font

**Dungeon Splits**
 - Splits HUD with tick time and PB comparison
 - Projected run time and time lost to lag

**Blood Rush Waypoints**
 - Master mode blood rush mob boxes for your class, in kill order

**Mimic Chest Highlight**
 - Highlights the F6/F7 mimic chest until killed

**Door Highlight** (from OdinClient)
 - Wither/blood door and key highlight (replaces Odin's)
 - Line to next door, per class

**Secret Hitboxes** (from OdinClient)
 - Full block hitboxes for secrets

**Hidden Mobs** (from NoammAddons)
 - Reveals invisible Shadow Assassins, Fels and stealthy blood mobs

**Leap Extras**
 - *Leap Menu Extras* (from NoammAddons)
   - Marks dead, in-core and last door opener in Odin's Leap Menu
   - Map Leap: click a teammate on the map to leap
 - *Leap Counter* (from NoammAddons)
   - Teammates at your F7 P3 spot

**Fast Leap** (experimental)
 - Left click a leap to auto leap to a set teammate
 - Per-class targets for each phase, edit with `/ao fastleap`
 - `@melody` and `@incore` targets with fallbacks
 - HEE3/TEE3 presets plus your own

**Alerts**
 - *Shadow Assassin Notify*
   - Alert when a Shadow Assassin is about to teleport
 - *Dupe Class Alert*
   - Alert when teammates share a class
 - *Freeze Display* (from NoammAddons)
   - Shows server freeze time

**Clear Blocks**
 - *I Hate Doors* (from NoammAddons)
   - Dungeon doors as colored glass
 - *Fuck Diorite* (from OdinClient)
   - Storm pillars as colored glass

</details>

<details>
<summary><b>Boss</b></summary>

**Shoot Timer**
 - *Storm* (idea from blade-addons)
   - Last breath countdown, then SHOOT!
 - *Necron*
   - 4.45s countdown from Necron's first line, then SHOOT!

**Relics**
 - *Relic Utils*
   - Blocks wrong M7 relic placements
   - Blocks SkyBlock menu after placing
 - *Relic Spawn Timer* (from NoammAddons)
   - Countdown to M7 relic spawn

**Maxor's Crystals** (from NoammAddons)
 - F7 P1 crystal timers and alert

**Dragon Extras** (from NoammAddons)
 - M7 dragon aim marker and arrow hits
 - ! Requires Odin's Wither Dragons

**Explosive Shot** (from NoammAddons)
 - Explosive Shot damage per enemy

**Gate Highlight** (from NoammAddons)
 - Highlights your F7 P3 gate until destroyed

**Death Bow Swap**
 - Swap slot and loadout after Death Bow in M7 Storm
 - ! Requires Queue Loadout

**Guards**
 - *Pane Click Guard*
   - Ignores clicks on blank glass panes
 - *Drop Guard*
   - Blocks dropping items during terminals
   - Override keybind
 - *Terminal Click Limit*
   - Holds back terminal clicks Hypixel would ignore
   - ! Requires Odin's Terminal Solver

**Livid Solver (C)** (from OdinClient)
 - Odin's Livid Solver plus ESP and tracer (replaces Odin's)

**Spirit Bear (C)** (from OdinClient)
 - Odin's Spirit Bear HUD plus highlight and tracer (replaces Odin's)

</details>

<details>
<summary><b>Render</b></summary>

**Highlight (C)** (from OdinClient)
 - Starred mobs, withers, bats and custom mobs (replaces Odin's)
 - Starred mob tracers
 - Teammate class glow

**Trajectories** (from OdinClient)
 - Pearl, bow and Rapid Fire paths

**Damage Splash** (from NoammAddons)
 - Shortens damage numbers (1.2m), keeps crit colors
 - Optional chat log of every hit (idea from NwjnAddons)

**Custom Scoreboard** (from NoammAddons)
 - Restyled scoreboard, optionally hides server ID

**CPS Display**
 - Displays cps for left, right, or both

**Camera (A)**
 - *Camera Tweaks* (from NoammAddons)
   - Custom FOV, Full Bright, no Blindness or Nausea
 - *Camera Helper* (from OdinClient)
   - Camera clip and custom third person distance
 - *Time Changer* (from NoammAddons)
   - Fixed time of day

**Lava To Water** (from NoammAddons)
 - Lava as see-through water

**No AOTV Paths** (from NoammAddons)
 - No ghost path blocks from AOTV

**Level Colors**
 - Custom SkyBlock level colors everywhere, edit with `/ao levelcolors`
 - Solid, gradient or per-character colors

**Name Changer**
 - Replaces your name everywhere with a nick
 - Color codes work (`&a`, `&#RRGGBB`)

**Item Customizer**
 - `/ao customize`: name, glint, model and dye of held item
 - Hypixel dye presets, animated dyes, wiki dye import and glint color
 - Only you see it

**Cosmetic Disabler**
 - Turns off Odin, kontext and IQ custom names, sizes and emblems

</details>

<details>
<summary><b>Skyblock</b></summary>

**Auto Rend**
 - Kuudra P4: rod cast throws Bonemerang, swaps to Tux, pulls on backbone
 - Step order presets

**Rend Action Spots**
 - Shows where you stood at each rend step
 - Kuudra's hitbox at backbone

**Diana Auto Warp**
 - Auto warp to next location after digging burrow
 - ! Requires SkyHanni's Burrow Guess

**Slayer**
 - Sven: possessed Alpha Chief highlight (idea from [CaribouStonks](https://github.com/Siroz555/CaribouStonks))
 - Voidgloom: laser phase timer
 - Inferno Demonlord: demon invulnerability timer, attunement and hits left

**Anky Timer**
 - Ticks until the Ankylosaurus' strength updates, anywhere (idea from [Devonian](https://github.com/Synnerz/devonian))

**Ghosts** (from OdinClient)
 - Shows invisible ghosts

**Corpse Highlight**
 - Highlights unopened Glacite Mineshaft corpses
 - Optional tracer and label

**Garden**
 - *Aloe Highlight*
   - Highlights aloe by growth stage in the Garden
 - *Jellybean Hider*
   - Hides the Magic Jellybean mutation above a Y level

**Auto GFS**
 - *Pearl Refill*
   - Auto refill pearls after set amount
 - *Auto GFS* (from OdinClient)
   - Refills dungeon items from sacks
   - Gets a draft on puzzle fail
 - *Kuudra Auto GFS*
   - Get TAP/TWAP after build

**Rejoin Timer** (from NoammAddons)
 - How long ago you were kicked from SkyBlock

</details>

<details>
<summary><b>Inventory</b></summary>

**Wardrobe Hotkeys (A)**
 - Supports Equipment Wardrobe
 - Auto close after use
 - Play sound on equip

**Loadout Hotkeys (A)**
 - Equip slot 1-12
 - Next and Previous page
 - Auto close after use, per-slot Keep Open
 - Play sound on equip

**Queue Loadout**
 - Auto equip loadout 1-12 on keybind (opens /loadouts)

**Inventory Buttons**
 - Command buttons around your inventory, place with `/ao buttons`

**Storage Tracker**
 - Remembers island chests, ender chest, backpacks, wardrobe, sacks, bags, pets and vault
 - Search with `/ao search`, find the chest or open the menu
 - Chest ESP, storage value with or without upgrades

**Experiment Solver**
 - Chronomatron and Ultrasequencer: marks next slots, blocks wrong clicks
 - Superpairs: remembers rewards, highlights pairs and powerups

**Auto Experiments** (from OdinClient)
 - First click Delay
 - Auto close Ultrasequencer one early
 - Auto start Ultrasequencer

**Auction Price Input** (from NoammAddons)
 - Text box instead of the auction price sign
 - Undercut mode

**Party Finder Extras** (from NoammAddons)
 - Missing classes and member stats

**Item Tooltip** (from NoammAddons)
 - Prices, creation date and item ID

**Minion Helper**
 - Claim minion keybind and auto close
 - Click item to auto place in fuel

**Calendar Date**
 - Real date and time of SkyBlock calendar events
 - Fear Mongerer arrival and Jerry's Workshop opening

**Highlight Trash**
 - Highlights junk M7 books in your inventory, optionally only in the Dungeon Hub

</details>

<details>
<summary><b>General</b></summary>

**AntoOdin GUI**
 - Opens AntoOdin's Click GUI (also `/ao`)
 - System font for both Click GUIs
 - Checkboxes in the HUD editor to hide HUDs per addon

**Fixes**
 - *Double Use Fix*
   - Stops daggers and rods using twice on blocks
 - *Disconnect Fix*
   - Stops Tarantula slayer disconnects
 - *Item Count Fix*
   - Shows counts on unstackable items
 - *Door Fix*
   - Fixes iron door rotations in F7 P3 section 3
 - *Mod Hider*
   - Hides mods from translation key checks
 - *Escrow Fix* (from OdinClient)
   - Reopens the AH or BZ after escrow closes it

**Sounds**
 - *Mono Audio* (from NoammAddons)
   - All game audio through a single channel
 - *Mute Ability Cooldown* (in the Misc dropdown, idea from Devonian)
   - Mutes the ability cooldown sound anywhere in SkyBlock
 - *Mute Demonlord Ghast* (in the Misc dropdown)
   - Mutes the ghast warn spam in Inferno Demonlord fights
 - *Quieter Blaze Fireballs* (in the Misc dropdown)
   - Turns down the blaze fireball sound on the Crimson Isle
 - *Mute Magic Find* (in the Dungeon Sounds dropdown)
   - Mutes the Magic Find drop jingle in dungeons
 - *Quiet Ice Fill* (in the Dungeon Sounds dropdown)
   - One ice break sound in Ice Fill
 - *Sound Manager* (from NoammAddons)
   - Per-sound volume 0-200%, open with `/ao sounds`
   - Recent tab shows last played pitch

**Chat**
 - *Chat Rules*
   - Title, sound, hide or command on chat messages, edit with `/ao chatrules`
   - Import NoFrills rules
   - Pre-defined spam filters
 - *Command Tooltip*
   - Shows the command a chat message runs on hover

**Unfocused Tweaks**
 - FPS cap past 250
 - Lower volume, FPS limit and skip rendering while tabbed out

**Auto Tip**
 - Runs /tipall on a timer

**Snappy Tappy** (from NoammAddons)
 - Last pressed of two opposing movement keys wins

**Auto Clicker** (from OdinClient)
 - Left/right click while holding a keybind
 - Item whitelist with `/ao ac`

**Waypoint Placer**
 - Right click blocks to add/remove Odin waypoints
 - Color presets with cycle keybind

</details>

<details>
<summary><b>Credits</b></summary>

Modules marked (from NoammAddons) are ported from [NoammAddons](https://github.com/Noamm9/NoammAddons) by Noamm9 (CC0-1.0), rebuilt on Odin.

Modules marked (from OdinClient) are from skies-starred's [OdinClient](https://github.com/skies-starred/OdinClient) (BSD 3-Clause), no longer maintained, updated to current Odin and MC.

</details>

<details>
<summary><b>Commands</b></summary>

`/ao trackmutation start|stop <jellybean|thunderling|aloe|devourer>`
 - Tracks crop collection and NPC profit

`/ao best [floor]`
 - Theoretical best run from PB splits

`/ao mapfont <name>`
 - Dungeon Map (A) font

`/ao sounds`
 - Opens Sound Manager

`/ao dev soundlog [phrase]`
 - Prints played sounds to chat

`/ao waypoints`
 - Opens Odin's waypoint manager

`/ao dwp preset [name|number]`
 - Presets for Odin's Dungeon Waypoints, `add`/`delete` to manage

`/ao ac add|remove|clear|list`
 - Auto Clicker whitelist

`/ao highlight add|remove|clear|list`
 - Custom Highlight (C) mobs

`/ao calc cata|skill|pet|drop|coin|usd|tax`
 - XP, drop chance, coin value and auction tax calculators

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
