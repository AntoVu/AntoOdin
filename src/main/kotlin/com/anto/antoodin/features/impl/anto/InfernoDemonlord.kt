package com.anto.antoodin.features.impl.anto

import com.anto.antoodin.features.SubFeature
import com.anto.antoodin.utils.HUD
import com.anto.antoodin.utils.SlayerQuest
import com.odtheking.odin.OdinMod.mc
import com.odtheking.odin.clickgui.settings.impl.SelectorSetting
import com.odtheking.odin.events.EntityEvent
import com.odtheking.odin.events.LevelEvent
import com.odtheking.odin.events.TickEvent
import com.odtheking.odin.events.core.on
import com.odtheking.odin.utils.Colors
import com.odtheking.odin.utils.noControlCodes
import com.odtheking.odin.utils.render.textDim
import com.odtheking.odin.utils.skyblock.Island
import com.odtheking.odin.utils.skyblock.LocationUtils
import com.odtheking.odin.utils.toFixed
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityTypes
import net.minecraft.world.entity.decoration.ArmorStand

/**
 * Your Inferno Demonlord's name tag stand, found like Voidgloom's: its tag stack holds "<you>'s SLAYER BOSS".
 * Shared by the Inferno Demonlord sub-features; each calls tick/update from its own handlers (only one runs per tick).
 */
private object DemonlordBoss {
    var inQuest = false
        private set
    var stand: ArmorStand? = null
        private set
    private var lastTick = -1L

    fun tick() {
        val time = mc.level?.gameTime ?: return
        if (time == lastTick) return
        lastTick = time
        if (time % 20 != 0L) return
        val now = LocationUtils.isCurrentArea(Island.CrimsonIsle) && SlayerQuest.sidebarHas("Inferno Demonlord")
        if (now == inQuest) return
        inQuest = now
        stand = null
        if (now) mc.level?.entitiesForRendering()?.forEach(::update)
    }

    fun update(entity: Entity) {
        if (!inQuest || entity !is ArmorStand || !entity.hasCustomName()) return
        val stands = if (mc.user.name in entity.name.string) SlayerQuest.neighborStands(entity) else listOf(entity)
        stands.firstOrNull { "Inferno Demonlord" in it.name.string.noControlCodes && SlayerQuest.isMine(it) }?.let { stand = it }
    }

    fun current() = stand?.takeIf { inQuest && !it.isRemoved }

    fun reset() {
        inQuest = false
        stand = null
    }
}

/** The boss is invulnerable for 2 s after its demons (wither skeleton Quazii, zombified piglin Typhoeus) spawn at it. */
object DemonInvulTimer : SubFeature(
    name = "Demon Invul Timer",
    description = "Inferno Demonlord: counts down the 2 s after your boss's demons spawn. Crimson Isle only."
) {
    enum class CountdownUnit { SECONDS, TICKS }

    private const val DURATION_MS = 2000L
    private val unit by SelectorSetting("Countdown Unit", CountdownUnit.SECONDS, desc = "Show the countdown in seconds or ticks.")
    private var end = 0L

    private val hud by HUD("$name HUD", "Time left until the boss can be hit.", false) { example ->
        val left = if (example) 1400L else (end - System.currentTimeMillis()).takeIf { it > 0 } ?: return@HUD 0 to 0
        val text = if (unit == CountdownUnit.TICKS) "${(left + 49) / 50}t" else "${(left / 1000.0).toFixed(1)}s"
        textDim("Invul: $text", 0, 0, Colors.MINECRAFT_RED)
    }

    init {
        on<TickEvent.End> { DemonlordBoss.tick() }
        on<EntityEvent.SetData> { DemonlordBoss.update(entity) }
        on<EntityEvent.Add> {
            if (entity.type != EntityTypes.WITHER_SKELETON && entity.type != EntityTypes.ZOMBIFIED_PIGLIN) return@on
            if (end > System.currentTimeMillis()) return@on
            val stand = DemonlordBoss.current() ?: return@on
            // ponytail: 6-block radius around your boss's tag, same guess as Voidgloom's laser; tune once seen in game
            if (entity.distanceToSqr(stand) <= 36.0) end = System.currentTimeMillis() + DURATION_MS
        }
        on<LevelEvent.Load> { DemonlordBoss.reset(); end = 0L }
    }

    override fun onDisable() { end = 0L }
}

/** The tag stand above your boss reads "<ATTUNEMENT> ♨<hits left> <timer>", e.g. "SPIRIT ♨8 03:57". */
object AttunementDisplay : SubFeature(
    name = "Attunement Display",
    description = "Inferno Demonlord: shows your boss's attunement and the hits left. Crimson Isle only."
) {
    private val regex = Regex("""(ASHEN|AURIC|CRYSTAL|SPIRIT) ♨(\d+)""")
    private val colors = mapOf(
        "ASHEN" to Colors.MINECRAFT_DARK_GRAY, "AURIC" to Colors.MINECRAFT_YELLOW,
        "CRYSTAL" to Colors.MINECRAFT_AQUA, "SPIRIT" to Colors.WHITE,
    )
    private var current: MatchResult? = null

    private val hud by HUD("$name HUD", "Your boss's attunement and hits left.", false) { example ->
        val (name, hits) = if (example) listOf("SPIRIT", "8") else current?.destructured?.toList() ?: return@HUD 0 to 0
        textDim("$name: $hits hits", 0, 0, colors[name] ?: Colors.WHITE)
    }

    init {
        on<TickEvent.End> {
            DemonlordBoss.tick()
            current = DemonlordBoss.current()?.let { stand ->
                SlayerQuest.neighborStands(stand).firstNotNullOfOrNull { regex.find(it.name.string.noControlCodes) }
            }
        }
        on<EntityEvent.SetData> { DemonlordBoss.update(entity) }
        on<LevelEvent.Load> { DemonlordBoss.reset(); current = null }
    }

    override fun onDisable() { current = null }
}
