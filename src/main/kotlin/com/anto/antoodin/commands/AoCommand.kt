package com.anto.antoodin.commands

import com.anto.antoodin.AntoOdin
import com.anto.antoodin.features.Calculators
import com.anto.antoodin.features.DwpPresets
import com.anto.antoodin.features.MutationTracker
import com.anto.antoodin.features.SoundLog
import com.anto.antoodin.features.impl.anto.ChatRules
import com.anto.antoodin.features.impl.anto.CleanMap
import com.anto.antoodin.features.impl.anto.ChatRulesScreen
import com.anto.antoodin.features.impl.anto.LevelColorsScreen
import com.anto.antoodin.features.impl.anto.DemonInvulTimer
import com.anto.antoodin.features.impl.anto.NecronTimer
import com.anto.antoodin.features.impl.anto.StormShootTimer
import com.anto.antoodin.features.impl.anto.DungeonSplits
import com.anto.antoodin.features.impl.anto.FastLeap
import com.anto.antoodin.features.impl.anto.FastLeapScreen
import com.anto.antoodin.features.impl.anto.InventoryButtonsScreen
import com.anto.antoodin.features.impl.anto.ItemCustomizeScreen
import com.anto.antoodin.features.impl.anto.ItemCustomizer
import com.anto.antoodin.features.impl.anto.StorageData
import com.anto.antoodin.features.impl.anto.StorageTracker
import com.anto.antoodin.features.impl.anto.WaypointPlacer
import com.anto.antoodin.features.impl.noamm.SoundManagerScreen
import com.anto.antoodin.features.impl.odinclient.AutoClicker
import com.anto.antoodin.features.impl.odinclient.Highlight
import com.anto.antoodin.utils.CountdownCues
import com.anto.antoodin.utils.SystemFonts
import com.github.stivais.commodore.Commodore
import com.github.stivais.commodore.utils.GreedyString
import com.odtheking.odin.OdinMod.mc
import com.odtheking.odin.features.ModuleManager
import com.odtheking.odin.features.impl.render.waypoints.WaypointScreen
import com.odtheking.odin.utils.Color
import com.odtheking.odin.utils.handlers.schedule
import com.odtheking.odin.utils.modMessage
import com.odtheking.odin.utils.skyblock.dungeon.Floor

val aoCommand = Commodore("ao") {
    runs { mc.schedule { mc.setScreenAndShow(AntoOdin.clickGUI) } }

    literal("trackmutation") {
        literal("start").executable {
            param("type").suggests { MutationTracker.MUTATIONS.keys }
            runs { type: String -> MutationTracker.start(type.lowercase()) }
        }
        literal("stop").executable {
            param("type").suggests { MutationTracker.MUTATIONS.keys }
            runs { type: String -> MutationTracker.stop(type.lowercase()) }
        }
    }

    literal("best").executable {
        param("floor").suggests { Floor.entries.map { it.name } }
        runs { floor: String? -> DungeonSplits.printBest(floor) }
    }

    // Opened next tick, after chat closes, so the chat screen doesn't replace it
    literal("sounds").runs { schedule(1) { mc.gui.setScreen(SoundManagerScreen(null)) } }

    // Debug tools
    literal("dev") {
        literal("soundlog").runs { phrase: GreedyString? -> SoundLog.command(phrase?.string) }
        // Temporary: tune the countdown sound cues, then replay a 2 s test countdown on the Demon Invul Timer HUD
        literal("cues").executable {
            param("sound").suggests { listOf("block.note_block.pling", "block.note_block.bell", "block.note_block.hat", "entity.experience_orb.pickup", "entity.arrow.hit_player", "block.anvil.land") }
            runs { sound: String?, displayMs: Int?, goIntervalMs: Int?, offsetTicks: Int?, beatIntervalTicks: Int? ->
                if (CountdownCues.command(sound, displayMs, goIntervalMs, offsetTicks, beatIntervalTicks)) DemonInvulTimer.test()
            }
        }
        // Temporary: start a timer anywhere, to try the cues without the fight
        literal("cuetest") {
            literal("demon").runs { DemonInvulTimer.test() }
            literal("storm").runs { StormShootTimer.test() }
            literal("necron").runs { NecronTimer.test() }
        }
    }

    // Storage Tracker: search works with the module off too, it only stops recording
    literal("search") {
        runs { text: GreedyString? -> StorageTracker.open(text?.string.orEmpty()) }
        literal("clear").runs {
            if (StorageTracker.isAlpha()) return@runs modMessage("§cStorage data can't be changed on the alpha server.")
            StorageData.clear()
            modMessage("Cleared the stored items for this profile.")
        }
    }

    literal("buttons").runs { schedule(1) { mc.gui.setScreen(InventoryButtonsScreen(null)) } }

    // Keyed by the held item's SkyBlock UUID, so plain items can't be customized
    literal("customize").runs {
        val stack = mc.player?.mainHandItem ?: return@runs
        val uuid = ItemCustomizer.uuid(stack) ?: return@runs modMessage("§cHold a SkyBlock item with a UUID (weapons, armor, tools...) to customize it.")
        schedule(1) { mc.gui.setScreen(ItemCustomizeScreen(stack, uuid)) }
    }

    literal("fastleap") {
        runs { schedule(1) { mc.gui.setScreen(FastLeapScreen(null)) } }
        // Testing: force a phase or step through them; clear goes back to automatic
        literal("phase").executable {
            param("phase").suggests { FastLeap.Phase.entries.map { it.name } }
            runs { phase: String -> FastLeap.forcePhase(phase) }
        }
        literal("next").runs { FastLeap.nextPhase() }
        literal("clear").runs { FastLeap.forcePhase(null) }
        literal("melody").runs { name: String, clicks: Int? -> FastLeap.forceMelody(name, clicks) }
    }
    literal("levelcolors").runs { schedule(1) { mc.gui.setScreen(LevelColorsScreen(null)) } }

    literal("chatrules") {
        runs { schedule(1) { mc.gui.setScreen(ChatRulesScreen(null)) } }
        literal("import").runs { modMessage(ChatRules.importNoFrills()) }
    }

    literal("ac") {
        literal("add") {
            for (side in listOf("left", "right")) literal(side).executable {
                param("key").suggests { listOf("LMB", "RMB", "MMB", "MB4", "MB5") }
                runs { key: String? -> AutoClicker.add(side, key) }
            }
        }
        literal("remove") { for (side in listOf("left", "right")) literal(side).runs { AutoClicker.remove(side) } }
        literal("clear") { for (side in listOf("left", "right", "all")) literal(side).runs { AutoClicker.clear(side) } }
        literal("list").runs { AutoClicker.list() }
    }

    literal("highlight") {
        literal("add").runs { arg: GreedyString -> Highlight.add(arg.string) }
        literal("remove").executable {
            param("name").suggests { Highlight.names() }
            runs { name: GreedyString -> Highlight.remove(name.string) }
        }
        literal("clear").runs { Highlight.clear() }
        literal("list").runs { Highlight.list() }
    }

    // Nullable greedy args, so Commodore never rejects the input and Calculators prints its own usage
    literal("calc") {
        runs { Calculators.run("", emptyList()) }
        for (type in Calculators.TYPES) literal(type).runs { args: GreedyString? ->
            Calculators.run(type, args?.string?.split(' ')?.filter { it.isNotBlank() }.orEmpty())
        }
    }

    // Odin's waypoint manager, plus the next placed waypoint's color
    literal("waypoints") {
        runs { schedule(1) { mc.setScreenAndShow(WaypointScreen(null)) } }

        literal("color").runs { hex: String ->
            if (!hex.matches(Regex("[0-9A-Fa-f]{8}"))) return@runs modMessage("Color hex not properly formatted! Use format RRGGBBAA")
            WaypointPlacer.color = Color(hex)
            modMessage("Color changed to: $hex")
        }
    }
    // Presets for Odin's Dungeon Waypoints "Next Waypoint Settings": a name or list number picks one
    literal("dwp") {
        literal("preset").executable {
            param("preset").suggests { DwpPresets.names() }
            runs { preset: String? -> if (preset == null) DwpPresets.list() else DwpPresets.apply(preset) }

            literal("add").runs { name: String, text: GreedyString? -> DwpPresets.add(name, text?.string) }
            literal("delete").executable {
                param("preset").suggests { DwpPresets.names() }
                runs { preset: String -> DwpPresets.delete(preset) }
            }
        }
    }

    // Dungeon Map (A) font: any installed font, or Minecraft for the vanilla one
    literal("mapfont").executable {
        param("name").suggests { listOf("Minecraft") + SystemFonts.names }
        runs { name: String ->
            if (!name.equals("Minecraft", true) && SystemFonts.find(name) == null) return@runs modMessage("§cNo installed font named $name.")
            CleanMap.font = name
            ModuleManager.configs.forEach { it.save() }
            modMessage("Map font set to $name.")
        }
    }
}
