package com.anto.antoodin.features.impl.anto

import com.anto.antoodin.features.SubFeature
import com.anto.antoodin.utils.HUD
import com.anto.antoodin.utils.SlayerQuest
import com.odtheking.odin.OdinMod.mc
import com.odtheking.odin.clickgui.settings.impl.BooleanSetting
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
import net.minecraft.world.entity.decoration.ArmorStand

/**
 * Tag stacks of your Inferno Demonlord and its demons. Each stack is a name line, an attunement line
 * ("SPIRIT ♨8 03:57") and "<you>'s SLAYER BOSS". Demons (Quazii, Typhoeus) are named in circled letters ("ⓆⓊⒶⓏⒾⒾ").
 * Shared by the Inferno Demonlord sub-features; each calls tick/update from its own handlers (only one runs per tick).
 */
private object Demonlord {
    val ATTUNEMENT = Regex("""(ASHEN|AURIC|CRYSTAL|SPIRIT) ♨(\d+)""")
    private val CIRCLED = Regex("[Ⓐ-ⓩ]{3,}")

    var inQuest = false
        private set
    /** When the last demon of yours appeared, in ms. */
    var demonSpawnedAt = 0L
        private set
    // Your attunement lines in the order they were confirmed; ownership is checked once, since a moving stack's lines
    // drift apart for a tick and a per-tick check flickers
    private val attunementStands = LinkedHashSet<ArmorStand>()
    private val labels = HashMap<ArmorStand, String>()
    private val seenDemons = HashSet<ArmorStand>()
    private var lastTick = -1L

    fun tick() {
        val time = mc.level?.gameTime ?: return
        if (time == lastTick) return
        lastTick = time
        attunementStands.removeIf { it.isRemoved }
        labels.keys.removeIf { it.isRemoved }
        seenDemons.removeIf { it.isRemoved }
        if (time % 20 != 0L) return
        val now = LocationUtils.isCurrentArea(Island.CrimsonIsle) && SlayerQuest.sidebarHas("Inferno Demonlord")
        if (now == inQuest) return
        reset()
        inQuest = now
        // Demons already out when the quest is noticed don't start the timer
        if (now) mc.level?.entitiesForRendering()?.forEach { update(it, seeding = true) }
    }

    // A tag stack's lines can arrive in any order, so a changed line with your name re-checks its neighbors too
    fun update(entity: Entity, seeding: Boolean = false) {
        if (!inQuest || entity !is ArmorStand || !entity.hasCustomName()) return
        val stands = if (mc.user.name in entity.name.string) SlayerQuest.neighborStands(entity) else listOf(entity)
        for (stand in stands) {
            val name = stand.name.string
            if (ATTUNEMENT.containsMatchIn(name)) {
                if (stand !in attunementStands && SlayerQuest.isMine(stand)) attunementStands += stand
            }
            else if (CIRCLED.containsMatchIn(name) && stand !in seenDemons && SlayerQuest.isMine(stand)) {
                seenDemons += stand
                if (!seeding) demonSpawnedAt = System.currentTimeMillis()
            }
        }
    }

    /** Label (e.g. "Demonlord", "QUAZII", null until its name line is seen) and attunement of your newest mob. */
    fun attunement(): Pair<String?, MatchResult>? {
        val stand = attunementStands.lastOrNull() ?: return null
        val match = ATTUNEMENT.find(stand.name.string.noControlCodes) ?: return null
        val label = labels[stand] ?: SlayerQuest.neighborStands(stand).map { it.name.string }.let { names ->
            names.firstNotNullOfOrNull { CIRCLED.find(it)?.value?.let(::uncircle) }
                ?: if (names.any { "Inferno Demonlord" in it }) "Demonlord" else null
        }?.also { labels[stand] = it }
        return label to match
    }

    private fun uncircle(s: String) = s.map { c -> if (c in 'Ⓐ'..'Ⓩ') 'A' + (c - 'Ⓐ') else if (c in 'ⓐ'..'ⓩ') 'A' + (c - 'ⓐ') else c }.joinToString("")

    fun reset() {
        inQuest = false
        demonSpawnedAt = 0L
        attunementStands.clear()
        labels.clear()
        seenDemons.clear()
    }
}

/** The boss is invulnerable for 2 s after one of its demons (Quazii, Typhoeus) appears. */
object DemonInvulTimer : SubFeature(
    name = "Demon Invul Timer",
    description = "Inferno Demonlord: counts down the 2 s after your boss's demons spawn. Crimson Isle only."
) {
    enum class CountdownUnit { SECONDS, TICKS }

    private const val DURATION_MS = 2000L
    private val unit by SelectorSetting("Countdown Unit", CountdownUnit.SECONDS, desc = "Show the countdown in seconds or ticks.")
    private val prefix by BooleanSetting("Invul Prefix", true, desc = "Shows \"Invul:\" before the countdown.")
    private val showUnit by BooleanSetting("Invul Unit", true, desc = "Shows the s or t after the countdown.")

    private val hud by HUD("$name HUD", "Time left until the boss can be hit.", false) { example ->
        val left = if (example) 1400L else (Demonlord.demonSpawnedAt + DURATION_MS - System.currentTimeMillis()).takeIf { it > 0 } ?: return@HUD 0 to 0
        val ticks = unit == CountdownUnit.TICKS
        val text = (if (ticks) "${(left + 49) / 50}" else (left / 1000.0).toFixed(1)) + if (!showUnit) "" else if (ticks) "t" else "s"
        textDim(if (prefix) "Invul: $text" else text, 0, 0, Colors.MINECRAFT_GREEN)
    }

    init {
        on<TickEvent.End> { Demonlord.tick() }
        on<EntityEvent.SetData> { Demonlord.update(entity) }
        on<LevelEvent.Load> { Demonlord.reset() }
    }
}

/** Attunement and hits left of your newest mob: the boss, or the demon that appeared last. */
object AttunementDisplay : SubFeature(
    name = "Attunement Display",
    description = "Inferno Demonlord: shows the attunement and hits left of your boss or its newest demon. Crimson Isle only."
) {
    private val colors = mapOf(
        "ASHEN" to Colors.MINECRAFT_DARK_GRAY, "AURIC" to Colors.MINECRAFT_YELLOW,
        "CRYSTAL" to Colors.MINECRAFT_AQUA, "SPIRIT" to Colors.WHITE,
    )
    private var current: Pair<String?, MatchResult>? = null

    private val hud by HUD("$name HUD", "Attunement and hits left of your boss or its newest demon.", false) { example ->
        val (label, m) = if (example) "Demonlord" to null else current ?: return@HUD 0 to 0
        val attunement = m?.groupValues?.get(1) ?: "SPIRIT"
        val hits = m?.groupValues?.get(2) ?: "8"
        textDim("${label?.let { "$it: " }.orEmpty()}$attunement ($hits hits)", 0, 0, colors[attunement] ?: Colors.WHITE)
    }

    init {
        on<TickEvent.End> {
            Demonlord.tick()
            current = if (Demonlord.inQuest) Demonlord.attunement() else null
        }
        on<EntityEvent.SetData> { Demonlord.update(entity) }
        on<LevelEvent.Load> { Demonlord.reset(); current = null }
    }

    override fun onDisable() { current = null }
}
