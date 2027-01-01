package com.anto.antoodin

import com.anto.antoodin.utils.Skit
import com.anto.antoodin.utils.Humanize
import com.anto.antoodin.utils.ServerTicks
import com.odtheking.odin.clickgui.ClickGUI
import com.odtheking.odin.clickgui.ui.Panel
import com.odtheking.odin.config.ModuleConfig
import com.odtheking.odin.features.Module
import com.odtheking.odin.features.impl.render.ClickGUIModule.PanelData
import com.odtheking.odin.events.core.EventBus
import com.odtheking.odin.features.ModuleManager
import com.anto.antoodin.features.impl.anto.*
import com.anto.antoodin.features.impl.noamm.*
import com.anto.antoodin.features.impl.odinclient.*
import com.anto.antoodin.features.impl.fixes.*
import com.anto.antoodin.events.dispatcher.FabricEventDispatcher
import com.anto.antoodin.commands.aoCommand
import com.anto.antoodin.features.DwpPresets
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback

object AntoOdin : ClientModInitializer {

    override fun onInitializeClient() {
        listOf(this, FabricEventDispatcher, DwpPresets, Humanize, ServerTicks, StorageData).forEach { EventBus.subscribe(it) }

        ModuleManager.registerModules(ModuleConfig("AntoOdin.json"), *modules.toTypedArray())

        JellybeanHider.registerModelHook()

        ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ -> aoCommand.register(dispatcher) }
    }

    private val modules: List<Module> = listOf(AntoClickGUI, WardrobeAddon, QueueLoadout, CPSDisplay, DianaAutoWarp, MinionHelper, LoadoutAddon, ExperimentAddon, DungeonSplits, AuctionPriceInput,
            HiddenMobs, GateHighlight, SnappyTappy, ExplosiveShot, MaxorsCrystals, ItemTooltip, DamageSplash, LavaToWater, NoAotvPaths,
            CustomScoreboard, DragonExtras, RejoinTimer, PartyFinderExtras, WaypointPlacer, DoorHighlight, AutoClicker, Trajectories, Highlight,
            SpiritBear, LividSolver, SecretHitboxes, Ghosts, HighlightTrash, UnfocusedTweaks, LevelColors, CalendarDate, DeathBowSwap,
            BloodRushWaypoints, AnkyTimer, ExperimentSolver, CorpseHighlight, InventoryButtons, ItemCustomizer, AutoTip, CleanMap, MimicChestHighlight, FastLeap,
            CosmeticDisabler, NameChanger, Fixes, Sounds, AutoGfs, Relics, ShootTimer, ClearBlocks, Camera, Garden, LeapExtras, Alerts, Chat, Guards, Slayer, StorageTracker, AutoRend, RendActionSpots)

    /** AntoOdin's own Click GUI: Odin's only shows Odin's modules since 0.4.2. */
    val clickGUI: ClickGUI by lazy {
        ClickGUI(Skit.all.map { category ->
            Panel(category, modules.filter { it.category == category }, AntoClickGUI.panelSetting.getOrPut(category.name) { PanelData(category.x, category.y) })
        })
    }
}
