// Feature idea from Devonian (GPL-3.0). Written from scratch for AntoOdin, no Devonian code is used.
package com.anto.antoodin.features.impl.anto

import com.anto.antoodin.utils.HUD
import com.anto.antoodin.utils.ServerTicks
import com.anto.antoodin.utils.Skit
import com.odtheking.odin.clickgui.settings.RenderableSetting.Companion.withDependency
import com.odtheking.odin.clickgui.settings.impl.BooleanSetting
import com.odtheking.odin.clickgui.settings.impl.NumberSetting
import com.odtheking.odin.events.LevelEvent
import com.odtheking.odin.events.TickEvent
import com.odtheking.odin.events.core.on
import com.odtheking.odin.events.core.onReceive
import com.odtheking.odin.features.Module
import com.odtheking.odin.utils.Colors
import com.odtheking.odin.utils.ServerUtils
import com.odtheking.odin.utils.noControlCodes
import com.odtheking.odin.utils.render.textDim
import com.odtheking.odin.utils.toFixed
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket
import net.minecraft.network.protocol.game.ClientboundSetTimePacket
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket
import net.minecraft.world.item.Items
import kotlin.math.ceil

/**
 * Hypixel recalculates your stats once every 20 server ticks. Armored Tank's strength stays after you swap off the
 * Ankylosaurus until the next recalculation, which lands the tick after the server's time packet (also every 20
 * ticks). Measured on a training dummy from the damage drop after swapping off, on four servers.
 */
object AnkyTimer : Module(
    name = "Anky Timer",
    description = "Ticks until Hypixel recalculates stats, when Armored Tank's strength from the Ankylosaurus updates.",
    category = Skit.SKYBLOCK
) {
    private val rodOnly by BooleanSetting("Rod Only", false, desc = "Only shows while holding a fishing rod. The last countdown after swapping off always shows.")
    private val pingOffset by BooleanSetting("Ping Offset", true, desc = "Counts down to the last moment a hit still reaches the server in time, using your measured ping.")
    private val manualOffset by NumberSetting("Manual Offset", 0, 0..500, 10, unit = "ms", desc = "Offset used when Ping Offset is off.").withDependency { !pingOffset }

    private val displayInTicks by BooleanSetting("Display in Ticks", true, desc = "Displays the timer in ticks instead of seconds.")
    private val symbolDisplay by BooleanSetting("Display Symbol", true, desc = "Displays s or t after the timer.")
    private val showPrefix by BooleanSetting("Show Prefix", true, desc = "Shows the prefix of the timer.")

    private val hud by HUD("Anky Timer", "Ticks until the Ankylosaurus' strength updates.", false) { example ->
        val text = when {
            example -> format(14)
            !visible() -> return@HUD 0 to 0
            else -> remaining()?.let(::format) ?: "${prefix()}§7--"
        }
        textDim(text, 0, 0, Colors.WHITE)
    }

    private const val PERIOD = 20

    // Server tick % 20 of the stat update; each server has its own
    @Volatile private var updatePhase: Int? = null

    @Volatile private var ankyOut = false
    // After swapping off, the countdown keeps showing until this server tick (the update that removes the strength)
    @Volatile private var lingerUntil = -1L

    private val petRegex = Regex("^(?:Autopet equipped your|You summoned your) (?:\\[Lvl \\d+] )?(.+?)!.*")
    private val despawnRegex = Regex("^You despawned your (.+?)!$")
    // Tab list Pet widget line, e.g. " [Lvl 100] Ankylosaurus"; Hypixel updates it on every pet change, loadouts included
    private val tabPetRegex = Regex("^ \\[Lvl \\d+](?: \\[\\d+✦])? (.+)$")

    init {
        // Netty thread, in order with the ping packets ServerTicks counts, so the tick is exact
        onReceive<ClientboundSetTimePacket> { updatePhase = ((ServerTicks.count + 1) % PERIOD).toInt() }

        onReceive<ClientboundSystemChatPacket> {
            if (overlay) return@onReceive
            val line = content.string.noControlCodes
            val pet = petRegex.find(line)?.groupValues?.get(1) ?: despawnRegex.find(line)?.let { "" } ?: return@onReceive
            setPet(pet)
        }

        // Only needs the Pet widget enabled in /tablist; not shown in dungeons
        onReceive<ClientboundPlayerInfoUpdatePacket> {
            if (ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME !in actions() &&
                ClientboundPlayerInfoUpdatePacket.Action.ADD_PLAYER !in actions()) return@onReceive
            for (entry in entries()) {
                val name = entry.displayName?.string ?: continue
                if (!name.startsWith(" [Lvl ")) continue
                tabPetRegex.find(name.noControlCodes)?.let { setPet(it.groupValues[1]) }
            }
        }

        // Loadouts menu shows the current pet in slot 21 (as Devonian reads it); only checked while that menu is open
        on<TickEvent.End> {
            val screen = mc.gui.screen() as? AbstractContainerScreen<*> ?: return@on
            if (!LoadoutAddon.loadoutRegex.matches(screen.title.string)) return@on
            val name = screen.menu.slots.getOrNull(21)?.item?.hoverName?.string?.noControlCodes ?: return@on
            if ("[Lvl " in name) setPet(name)
        }

        // Every server has its own phase
        on<LevelEvent.Load> { updatePhase = null }
    }

    private fun setPet(pet: String) {
        val anky = "Ankylosaurus" in pet
        if (ankyOut && !anky) lingerUntil = ServerTicks.count + (remaining() ?: 0)
        ankyOut = anky
    }

    /**
     * Ticks left to land a hit before the next stat update, or null while the phase isn't known yet. The tick count
     * runs half a ping behind the server and a hit takes another half to arrive, so the deadline moves a full ping earlier.
     */
    fun remaining(): Int? {
        val phase = updatePhase ?: return null
        val offsetTicks = ceil((if (pingOffset) ServerUtils.averagePing else manualOffset) / 50.0).toLong()
        return Math.floorMod(phase - ServerTicks.count - offsetTicks, PERIOD.toLong()).toInt()
    }

    private fun visible(): Boolean {
        if (ServerTicks.count <= lingerUntil) return true
        if (!ankyOut) return false
        return !rodOnly || mc.player?.mainHandItem?.`is`(Items.FISHING_ROD) == true
    }

    // Same format and colors as Odin's Tick Timers: the colon takes the prefix color, green/gold/red at 66% and 33% left
    private fun format(ticks: Int): String {
        val color = when {
            ticks >= PERIOD * 0.66 -> "§a"
            ticks >= PERIOD * 0.33 -> "§6"
            else -> "§c"
        }
        val time = if (displayInTicks) "$ticks${if (symbolDisplay) "t" else ""}" else "${(ticks / 20f).toFixed()}${if (symbolDisplay) "s" else ""}"
        return prefix() + color + time
    }

    private fun prefix() = if (showPrefix) "§6Anky: " else ""
}
