package com.anto.antoodin.features.impl.anto

import com.anto.antoodin.features.SubFeature
import com.anto.antoodin.utils.CountdownCues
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
import com.odtheking.odin.utils.modMessage
import com.odtheking.odin.utils.noControlCodes
import com.odtheking.odin.utils.render.textDim
import com.odtheking.odin.utils.skyblock.Island
import com.odtheking.odin.utils.skyblock.LocationUtils
import com.odtheking.odin.utils.handlers.ServerTick
import com.odtheking.odin.utils.toFixed
import net.minecraft.locale.Language
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style
import net.minecraft.util.FormattedCharSequence
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.decoration.ArmorStand
import java.util.Optional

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
    /** Server tick (Odin's ServerTick.now) the last demon of yours appeared on; -1 if none. */
    var demonSpawnTick = -1L
        private set
    // Your attunement lines in the order they were confirmed; ownership is checked once, since a moving stack's lines
    // drift apart for a tick and a per-tick check flickers
    private val attunementStands = LinkedHashSet<ArmorStand>()
    private val seenDemons = HashSet<ArmorStand>()
    // Attunement and demon lines not yet confirmed as yours: your name line can land a tick later or slightly off,
    // so they are re-checked every tick instead of waiting for their next name change (the tag timer, once a second)
    private val pending = HashSet<ArmorStand>()
    private var lastTick = -1L

    fun tick() {
        val time = mc.level?.gameTime ?: return
        if (time == lastTick) return
        lastTick = time
        attunementStands.removeIf { it.isRemoved }
        seenDemons.removeIf { it.isRemoved }
        pending.removeIf { it.isRemoved }
        if (inQuest) pending.toList().forEach { check(it, seeding = false) }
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
        stands.forEach { check(it, seeding) }
    }

    private fun check(stand: ArmorStand, seeding: Boolean) {
        val name = stand.name.string
        val demon = !ATTUNEMENT.containsMatchIn(name)
        if (demon && !CIRCLED.containsMatchIn(name)) return
        if (stand in (if (demon) seenDemons else attunementStands)) return
        if (!SlayerQuest.isMine(stand)) { pending += stand; return }
        pending -= stand
        if (!demon) attunementStands += stand
        else {
            seenDemons += stand
            if (!seeding) {
                demonSpawnTick = ServerTick.now
                DemonInvulTimer.started()
            }
        }
    }

    // The timer and the color codes before it; Hypixel may send the whole tag as one string with § codes
    private val TIMER = Regex("""\s*(?:§.)*\d+:\d+""")

    /** Your newest mob's attunement line as styled on its tag ("SPIRIT ♨8" in bold white), without the timer. */
    fun attunement(): FormattedCharSequence? {
        // Newest of yours still showing an attunement line
        val stand = attunementStands.lastOrNull { ATTUNEMENT.containsMatchIn(it.name.string.noControlCodes) } ?: return null
        val parts = ArrayList<Pair<Style, String>>()
        stand.name.visit({ style, text ->
            val timer = TIMER.find(text)
            parts += style to (timer?.let { text.substring(0, it.range.first) } ?: text)
            if (timer != null) Optional.of(Unit) else Optional.empty()
        }, Style.EMPTY)
        val out = Component.empty()
        parts.forEachIndexed { i, (style, text) -> out.append(Component.literal(if (i == parts.lastIndex) text.trimEnd() else text).withStyle(style)) }
        return Language.getInstance().getVisualOrder(out)
    }

    /** /ao dev cues: starts the countdown as if a demon spawned now. */
    fun testSpawn() {
        demonSpawnTick = ServerTick.now
        DemonInvulTimer.started()
    }

    fun reset() {
        inQuest = false
        demonSpawnTick = -1L
        attunementStands.clear()
        seenDemons.clear()
        pending.clear()
    }
}

/** The boss is invulnerable for 2 s (40 server ticks) after one of its demons (Quazii, Typhoeus) appears. */
object DemonInvulTimer : SubFeature(
    name = "Demon Invul Timer",
    description = "Inferno Demonlord: counts down the 2 s after your boss's demons spawn, then shows HIT!. Crimson Isle only."
) {
    enum class CountdownUnit { SECONDS, TICKS }

    /** /ao dev cues: runs a countdown on this HUD with the current cue values. */
    fun test() {
        if (!enabled || !beat) return modMessage("§cTurn on Slayer > Demon Invul Timer and Invul Beat (and its HUD) to see and hear the test.")
        Demonlord.testSpawn()
    }

    // Counted in server ticks, so it slows down with the server when it lags
    private const val DURATION_TICKS = 40L
    private val unit by SelectorSetting("Countdown Unit", CountdownUnit.SECONDS, desc = "Show the countdown in seconds or ticks.")
    private val prefix by BooleanSetting("Invul Prefix", true, desc = "Shows \"Invul:\" before the countdown.")
    private val showUnit by BooleanSetting("Invul Unit", true, desc = "Shows the s or t after the countdown.")
    private val beat by BooleanSetting("Invul Beat", true, desc = "Plays a rising beat at 2, 1.5, 1 and 0.5 s left, then 3 sounds 0.25 s apart from 0.")
    private val cues = CountdownCues.Timer()

    /** Called when the countdown starts: no server tick reports the full 2 s, so its beat plays here. */
    fun started() {
        cues.reset()
        if (enabled) cues.tick(DURATION_TICKS.toInt(), beat)
    }

    private val hud by HUD("$name HUD", "Time left until the boss can be hit.", false) { example ->
        val left = if (example) 28L else if (Demonlord.demonSpawnTick < 0) return@HUD 0 to 0
            else Demonlord.demonSpawnTick + DURATION_TICKS - ServerTick.now
        val ticks = unit == CountdownUnit.TICKS
        val text = when {
            left > 0 -> (if (ticks) "$left" else (left / 20.0).toFixed(2)) + if (!showUnit) "" else if (ticks) "t" else "s"
            cues.going() -> "HIT!"
            else -> return@HUD 0 to 0
        }
        textDim(if (prefix && left > 0) "Invul: $text" else text, 0, 0, Colors.MINECRAFT_GREEN)
    }

    init {
        on<TickEvent.End> { Demonlord.tick() }
        on<EntityEvent.SetData> { Demonlord.update(entity) }
        on<LevelEvent.Load> { Demonlord.reset(); cues.reset() }

        // Netty thread, once per server tick, so every tick of the countdown is seen once
        on<TickEvent.Server> {
            if (Demonlord.demonSpawnTick < 0) return@on
            val left = (Demonlord.demonSpawnTick + DURATION_TICKS - ServerTick.now).toInt()
            if (left >= -20) cues.tick(left, beat)
        }
    }
}

/** Attunement and hits left of your newest mob: the boss, or the demon that appeared last. */
object AttunementDisplay : SubFeature(
    name = "Attunement Display",
    description = "Inferno Demonlord: shows the attunement and hits left of your boss or its newest demon. Crimson Isle only."
) {
    private val EXAMPLE = Language.getInstance().getVisualOrder(Component.literal("§f§lSPIRIT§r§f ♨8"))

    private val hud by HUD("$name HUD", "Attunement and hits left of your boss or its newest demon.", false) { example ->
        textDim((if (example) EXAMPLE else Demonlord.attunement().takeIf { Demonlord.inQuest }) ?: return@HUD 0 to 0, 0, 0)
    }

    init {
        on<TickEvent.End> { Demonlord.tick() }
        on<EntityEvent.SetData> { Demonlord.update(entity) }
        on<LevelEvent.Load> { Demonlord.reset() }
    }
}
