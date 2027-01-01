// Backbone timer length from IQ by iqaddons (Apache-2.0): 22 server ticks minus a 2-tick advance
package com.anto.antoodin.features.impl.anto

import com.anto.antoodin.events.FrameEvent
import com.anto.antoodin.utils.Humanize
import com.anto.antoodin.utils.RendItems
import com.anto.antoodin.utils.ServerTicks
import com.anto.antoodin.utils.Skit
import com.anto.antoodin.utils.leftClick
import com.anto.antoodin.utils.rightClick
import com.odtheking.odin.clickgui.settings.RenderableSetting.Companion.withDependency
import com.odtheking.odin.clickgui.settings.impl.BooleanSetting
import com.odtheking.odin.clickgui.settings.impl.NumberSetting
import com.odtheking.odin.clickgui.settings.impl.SelectorSetting
import com.odtheking.odin.events.LevelEvent
import com.odtheking.odin.events.TickEvent
import com.odtheking.odin.events.core.on
import com.odtheking.odin.events.core.onSend
import com.odtheking.odin.features.Module
import com.odtheking.odin.utils.itemId
import com.odtheking.odin.utils.modMessage
import com.odtheking.odin.utils.skyblock.Island
import com.odtheking.odin.utils.skyblock.KuudraUtils
import com.odtheking.odin.utils.skyblock.LocationUtils
import net.minecraft.network.protocol.game.ServerboundUseItemPacket
import net.minecraft.world.InteractionHand

object AutoRend : Module(
    name = "Auto Rend",
    description = "In Kuudra's last phase, casting a fishing rod throws the Bonemerang, runs your sequence and pulls when the backbone hits.",
    category = Skit.SKYBLOCK
) {
    private val kuudraOnly by BooleanSetting("Kuudra P4 Only", true, desc = "Only runs in Kuudra's last phase. Turn off to test anywhere.")
    private val sequence by SelectorSetting("Sequence", Sequence.LETH_ICE_LOADOUT, desc = "Order of the steps after the Bonemerang throw: Leth = lethality weapon, Ice = Ice Spray, Tux = Tux loadout; a last Leth only swaps back to it without clicking. Steps the pull catches up with are skipped.")
    private val lethality by SelectorSetting("Lethality Weapon", Lethality.AOTS, desc = "Right clicked where the sequence puts it. None skips it.")
    private val iceSpray by BooleanSetting("Ice Spray", false, desc = "Right clicks the Ice Spray Wand where the sequence puts it.")
    private val tuxSlot by NumberSetting("Tux Slot", 1, 1..12, 1, desc = "Loadout queued in the sequence. Needs Queue Loadout enabled.")
    private val afterLoadoutDelay by NumberSetting("After Loadout Delay", 0, 0..1000, 10, desc = "Earliest time after the throw for the steps after the loadout, so Kuudra is in range. They also wait for the loadout menu to close.", unit = "ms")
    private val afterLoadoutVariety by NumberSetting("After Loadout Variety", 100, 0..300, 10, desc = "Random extra delay added on top of After Loadout Delay.", unit = "ms")
    private val pullWith by SelectorSetting("Pull With", Pull.BONEMERANG, desc = "Left clicked Backbone Ticks after the throw.")
    private val swapAfterPull by BooleanSetting("Swap After Pull", false, desc = "Queues the Kill Set loadout after the pull.")
    private val killSet by NumberSetting("Kill Set", 2, 1..12, 1, desc = "Loadout queued after the pull.").withDependency { swapAfterPull }
    private val backboneTicks by NumberSetting("Backbone Ticks", 20, 10..40, 1, desc = "Server ticks from the throw to the pull.")
    private val throwDelay by NumberSetting("Throw Delay", 0, 0..100, 5, desc = "Delay in milliseconds before the Bonemerang swap, its throw, and the pull's swap and click. Keep it low: the throw must beat the Ankylosaurus stat update.", unit = "ms")
    private val throwDelayVariety by NumberSetting("Throw Delay Variety", 30, 0..100, 5, desc = "Random extra delay added on top of Throw Delay.", unit = "ms")
    private val actionDelay by NumberSetting("Action Delay", 30, 0..200, 5, desc = "Delay in milliseconds between the other steps.", unit = "ms")
    private val actionDelayVariety by NumberSetting("Action Delay Variety", 25, 0..200, 5, desc = "Random extra delay added on top of Action Delay.", unit = "ms")
    private val debug by BooleanSetting("Debug Messages", false, desc = "Chat lines with each run's timings and why a run stopped.")

    private enum class Step { LETHALITY, ICE_SPRAY, LOADOUT, SWAP_BACK }

    @Suppress("unused")
    private enum class Sequence(private val label: String, val steps: List<Step>) {
        LETH_ICE_LOADOUT("Leth, Ice, Tux", listOf(Step.LETHALITY, Step.ICE_SPRAY, Step.LOADOUT)),
        LETH_LOADOUT_ICE("Leth, Tux, Ice", listOf(Step.LETHALITY, Step.LOADOUT, Step.ICE_SPRAY)),
        LOADOUT_LETH_ICE("Tux, Leth, Ice", listOf(Step.LOADOUT, Step.LETHALITY, Step.ICE_SPRAY)),
        LETH_LOADOUT_ICE_BACK("Leth, Tux, Ice, Leth", listOf(Step.LETHALITY, Step.LOADOUT, Step.ICE_SPRAY, Step.SWAP_BACK));
        override fun toString() = label
    }

    @Suppress("unused")
    private enum class Lethality(private val label: String, val ids: Set<String>) {
        NONE("None", emptySet()),
        AOTS("AOTS", RendItems.AOTS),
        FLAY("Flay", RendItems.FLAY),
        PITCHFORK("Pitchfork", RendItems.PITCHFORK);
        override fun toString() = label
    }

    @Suppress("unused")
    private enum class Pull(private val label: String, val ids: Set<String>) {
        BONEMERANG("Bonemerang", RendItems.BONEMERANG),
        TERMINATOR("Terminator", RendItems.TERMINATOR);
        override fun toString() = label
    }

    /** One swap or click. [fast] ones wait Throw Delay before running, the rest Action Delay; [gated] ones also wait for the loadout. */
    private class Action(val fast: Boolean, val gated: Boolean = false, val run: () -> Unit)

    private const val COOLDOWN_MS = 3000L
    // How long the pull waits past its time for the Tux loadout menu to close
    private const val PULL_GRACE_MS = 1000L

    private val actions = ArrayDeque<Action>()
    private var nextAt = 0L        // earliest time the next action may run, rolled once per wait
    private var running = false
    private var pulling = false
    private var startedAt = 0L
    private var awaitingThrow = false
    private var throwTick = -1L    // ServerTicks.count when the Bonemerang use packet went out
    private var afterLoadoutAt = Long.MAX_VALUE
    private var pullDueAt = 0L
    private var clientTicks = 0L
    private var clickTick = -1L    // clientTicks when the last click was queued
    private var loadoutSeen = false
    private var menuWasOpen = false

    init {
        onSend<ServerboundUseItemPacket> {
            if (hand != InteractionHand.MAIN_HAND) return@onSend
            val player = mc.player ?: return@onSend
            val held = player.mainHandItem
            if (awaitingThrow && held.itemId in RendItems.BONEMERANG) {
                awaitingThrow = false
                throwTick = ServerTicks.count
                afterLoadoutAt = System.currentTimeMillis() + Humanize.ms(afterLoadoutDelay, afterLoadoutVariety)
                debug("thrown ${System.currentTimeMillis() - startedAt} ms after the cast")
                return@onSend
            }
            // No bobber out means this is a cast, not a reel in
            if (!RendItems.isRodCast(player)) return@onSend
            if (running || System.currentTimeMillis() - startedAt < COOLDOWN_MS || !inPhase()) return@onSend
            start()
        }

        on<TickEvent.End> { clientTicks++ }

        on<FrameEvent> { if (running) update() }

        on<LevelEvent.Load> { cancel("world changed") }
    }

    override fun onDisable() {
        cancel("module disabled")
        super.onDisable()
    }

    private fun inPhase() = !kuudraOnly || (LocationUtils.currentArea == Island.Kuudra && KuudraUtils.phase == 4)

    private fun hotbarSlot(ids: Set<String>): Int? {
        val inv = mc.player?.inventory ?: return null
        return (0..8).firstOrNull { inv.getItem(it).itemId in ids }
    }

    private fun findItem(ids: Set<String>, name: String): Int? =
        hotbarSlot(ids) ?: null.also { modMessage("§eAuto Rend: no $name in your hotbar, skipped.") }

    private fun start() {
        if (!QueueLoadout.enabled) return modMessage("§cAuto Rend needs Queue Loadout enabled to equip loadout $tuxSlot.")
        val bone = hotbarSlot(RendItems.BONEMERANG) ?: return modMessage("§cAuto Rend: no Bonemerang in your hotbar.")
        val leth = if (lethality == Lethality.NONE) null else findItem(lethality.ids, lethality.toString())
        val ice = if (iceSpray) findItem(RendItems.ICE_SPRAY, "Ice Spray Wand") else null

        running = true
        pulling = false
        startedAt = System.currentTimeMillis()
        throwTick = -1L
        afterLoadoutAt = Long.MAX_VALUE
        pullDueAt = 0L
        loadoutSeen = false
        menuWasOpen = false
        debugStep("Rod Cast")

        actions.clear()
        actions += Action(fast = true) { select(bone) }
        actions += Action(fast = true) { awaitingThrow = true; click(::rightClick); debugStep("Bonemerang Throw") }
        // The first action after the loadout waits for it
        var gate = false
        fun add(run: () -> Unit) {
            actions += Action(fast = false, gated = gate, run = run)
            gate = false
        }
        for (step in sequence.steps) when (step) {
            Step.LETHALITY -> leth?.let { add { select(it) }; add { click(::rightClick); debugStep(lethality.toString()) } }
            Step.ICE_SPRAY -> ice?.let { add { select(it) }; add { click(::rightClick); debugStep("Ice Spray") } }
            Step.LOADOUT -> { add { QueueLoadout.queue(tuxSlot); debug("Tux loadout $tuxSlot queued"); debugStep("Tux Queued") }; gate = true }
            Step.SWAP_BACK -> leth?.let { add { select(it); debugStep("Hold $lethality") } }
        }
        nextAt = startedAt + roll(actions.first())
    }

    private fun update() {
        // Any menu except the loadout menu the Tux / Kill Set queue opens stops the run
        val screen = mc.gui.screen()
        if (screen != null && !LoadoutAddon.loadoutRegex.containsMatchIn(screen.title.string)) return cancel("menu \"${screen.title.string}\" opened")
        if (screen != null && !loadoutSeen) {
            loadoutSeen = true
            debug("loadout menu opened")
        }
        if (menuWasOpen && screen == null) debugStep(if (pulling) "Kill Set Menu Closed" else "Tux Menu Closed")
        menuWasOpen = screen != null
        if (kuudraOnly && !inPhase()) return cancel("left Kuudra P4")

        val now = System.currentTimeMillis()
        if (!pulling && pullDue(now)) {
            if (pullDueAt == 0L) pullDueAt = now
            if (screen == null) startPull(now)
            else if (now - pullDueAt > PULL_GRACE_MS) return cancel("loadout menu still open $PULL_GRACE_MS ms after the pull time")
        }
        if (!running) return

        // A step never runs in the same client tick as a queued click, so the click is used before the next swap
        if (now < nextAt || clickTick == clientTicks) return
        val action = actions.firstOrNull() ?: return if (pulling) finish() else Unit
        if (action.gated && !(loadoutSeen && screen == null && now >= afterLoadoutAt)) return
        actions.removeFirst()
        action.run()
        actions.firstOrNull()?.let { nextAt = now + roll(it) }
    }

    private fun roll(action: Action) =
        if (action.fast) Humanize.ms(throwDelay, throwDelayVariety) else Humanize.ms(actionDelay, actionDelayVariety)

    private fun pullDue(now: Long): Boolean {
        // The throw's use packet never went out (e.g. the click was eaten)
        if (throwTick < 0) {
            if (now - startedAt > COOLDOWN_MS) cancel("the throw never went out")
            return false
        }
        return ServerTicks.count - throwTick >= backboneTicks
    }

    // The pull is the deadline: steps that haven't run yet are dropped
    private fun startPull(now: Long) {
        pulling = true
        if (actions.isNotEmpty()) debug("§epull came first, skipped ${actions.size} step(s)")
        actions.clear()
        if (!loadoutSeen) debug("§cthe Tux loadout menu never opened")
        val slot = hotbarSlot(pullWith.ids) ?: return modMessage("§cAuto Rend: no $pullWith in your hotbar.").also { cancel("no pull item") }
        actions += Action(fast = true) { select(slot) }
        actions += Action(fast = true) {
            click(::leftClick)
            debugStep("Pull")
            debug("pulled ${ServerTicks.count - throwTick} server ticks after the throw")
        }
        if (swapAfterPull) actions += Action(fast = false) { QueueLoadout.queue(killSet); debugStep("Kill Set Queued") }
        nextAt = now + roll(actions.first())
    }

    private fun debugStep(label: String) {
        val tick = if (throwTick >= 0) ", tick ${ServerTicks.count - throwTick}" else ""
        debug("$label §7+${System.currentTimeMillis() - startedAt}ms$tick")
    }

    private fun select(slot: Int) {
        mc.player?.inventory?.selectedSlot = slot
    }

    private fun click(press: () -> Unit) {
        press()
        clickTick = clientTicks
    }

    private fun finish() {
        running = false
        pulling = false
        awaitingThrow = false
        throwTick = -1L
        actions.clear()
    }

    private fun debug(text: String) {
        if (debug) modMessage("§7[Auto Rend] §f$text")
    }

    private fun cancel(reason: String) {
        if (!running) return
        debug("§cstopped: $reason")
        QueueLoadout.cancel()
        finish()
    }
}
