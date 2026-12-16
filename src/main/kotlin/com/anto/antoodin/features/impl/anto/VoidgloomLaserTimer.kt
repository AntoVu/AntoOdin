package com.anto.antoodin.features.impl.anto

import com.anto.antoodin.features.SubFeature
import com.anto.antoodin.utils.SlayerQuest
import com.odtheking.odin.clickgui.settings.impl.NumberSetting
import com.odtheking.odin.events.EntityEvent
import com.odtheking.odin.events.LevelEvent
import com.odtheking.odin.events.TickEvent
import com.odtheking.odin.events.core.on
import com.odtheking.odin.utils.Colors
import com.odtheking.odin.utils.handlers.ServerTick
import com.odtheking.odin.utils.noControlCodes
import com.odtheking.odin.utils.render.textDim
import com.odtheking.odin.utils.toFixed
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.monster.Guardian
import kotlin.math.roundToLong

/**
 * Voidgloom Seraph's laser phase starts when a guardian spawns at your boss. Counts down from then.
 * Your boss is found like Alpha Chief Solver's: its name tag stack holds your "Spawned by" line.
 */
object VoidgloomLaserTimer : SubFeature(
    name = "Laser Timer",
    description = "Voidgloom Seraph: counts down the laser phase from when the guardian appears at your boss."
) {
    private val duration by NumberSetting("Laser Duration", 8.0, 1.0..15.0, 0.1, desc = "Seconds the laser phase lasts.", unit = "s")

    private var inQuest = false
    private var bossStand: ArmorStand? = null
    // Server tick (Odin's ServerTick.now) the laser phase ends on, so it slows down with the server when it lags
    private var laserEnd = 0L
    private var ticks = 0

    private val hud by HUD("$name HUD", "Seconds left in the laser phase.", false) { example ->
        val left = if (example) 5.2 else (laserEnd - ServerTick.now).takeIf { it > 0 }?.div(20.0) ?: return@HUD 0 to 0
        textDim("Laser: ${left.toFixed(1)}s", 0, 0, Colors.MINECRAFT_LIGHT_PURPLE)
    }

    init {
        on<TickEvent.End> {
            if (ticks++ % 20 != 0 || inQuest == SlayerQuest.sidebarHas("Voidgloom Seraph")) return@on
            inQuest = !inQuest
            reset()
            if (inQuest) mc.level?.entitiesForRendering()?.forEach(::findBoss)
        }

        on<EntityEvent.SetData> { if (inQuest) findBoss(entity) }

        on<EntityEvent.Add> {
            if (entity !is Guardian || laserEnd > ServerTick.now) return@on
            val stand = bossStand?.takeIf { !it.isRemoved } ?: return@on
            // ponytail: 6-block radius around the name tag is a guess; tune once seen in game
            if (entity.distanceToSqr(stand) <= 36.0) laserEnd = ServerTick.now + (duration * 20).roundToLong()
        }

        on<LevelEvent.Load> {
            inQuest = false
            reset()
        }
    }

    override fun onDisable() {
        inQuest = false
        reset()
    }

    private fun findBoss(entity: Entity) {
        if (entity !is ArmorStand || !entity.hasCustomName()) return
        val stands = if (mc.user.name in entity.name.string) SlayerQuest.neighborStands(entity) else listOf(entity)
        stands.firstOrNull { "Voidgloom Seraph" in it.name.string.noControlCodes && SlayerQuest.isMine(it) }?.let { bossStand = it }
    }

    private fun reset() {
        bossStand = null
        laserEnd = 0L
    }
}
