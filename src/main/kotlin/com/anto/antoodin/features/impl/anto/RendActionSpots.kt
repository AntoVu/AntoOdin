package com.anto.antoodin.features.impl.anto

import com.anto.antoodin.events.FrameEvent
import com.anto.antoodin.utils.RendItems
import com.anto.antoodin.utils.ServerTicks
import com.anto.antoodin.utils.Skit
import com.odtheking.odin.clickgui.settings.impl.BooleanSetting
import com.odtheking.odin.events.LevelEvent
import com.odtheking.odin.events.RenderExtractEvent
import com.odtheking.odin.events.core.on
import com.odtheking.odin.events.core.onSend
import com.odtheking.odin.features.Module
import com.odtheking.odin.utils.Color
import com.odtheking.odin.utils.Colors
import com.odtheking.odin.utils.itemId
import com.odtheking.odin.utils.render.BoxStyle
import com.odtheking.odin.utils.render.drawLine
import com.odtheking.odin.utils.render.drawStyledBox
import com.odtheking.odin.utils.render.drawText
import com.odtheking.odin.utils.skyblock.Island
import com.odtheking.odin.utils.skyblock.KuudraUtils
import com.odtheking.odin.utils.skyblock.LocationUtils
import net.minecraft.client.player.LocalPlayer
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket
import net.minecraft.network.protocol.game.ServerboundUseItemPacket
import net.minecraft.world.InteractionHand
import net.minecraft.world.level.ClipContext
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

object RendActionSpots : Module(
    name = "Rend Action Spots",
    description = "Outlines where you stood at each step of your last rend, labeled with the step and its time from the rod cast. Cleared when the next rend starts.",
    category = Skit.SKYBLOCK
) {
    private val kuudraOnly by BooleanSetting("Kuudra P4 Only", true, desc = "Only records in Kuudra's last phase. Turn off to test anywhere.")
    private val showKuudra by BooleanSetting("Show Kuudra Hitbox", true, desc = "Outlines Kuudra's hitbox where it was when the backbone hit, 20 server ticks after the throw.")

    private const val BACKBONE_TICKS = 20
    // How long steps are recorded after the cast, and again after the throw
    private const val WINDOW_MS = 3000L
    // How long after a Hollow Wand click the cast still belongs to the same rend
    private const val WAND_WINDOW_MS = 5000L
    // How long before the loadout menu opens its command can have been sent
    private const val MENU_WAIT_MS = 2000L
    // How far out the Bonemerang turns around, measured on a dummy (13.6-14.5, read once per tick)
    private const val BONE_RANGE = 14.5
    private const val AOTS_RANGE = 100.0
    // Three lines 15 degrees apart from 1.2 above the feet, sneaking or not. Each hits what its world-aligned box touches
    // on the way. Fits all 49 dummy shots (range 5.1-5.2, half size 0.975-0.98); the particles fly further, to 6.5
    private const val PITCHFORK_RANGE = 5.15
    private const val PITCHFORK_HIT_SIZE = 0.98
    // Flay / Soul Whip: 132 points along an arc from the eyes, t = point / 120. Fits all 53 dummy shots (half size 0.499-0.521)
    private const val FLAY_LAST_POINT = 131
    private const val FLAY_HIT_SIZE = 0.5
    private const val PITCHFORK_HEIGHT = 1.2
    private const val PITCHFORK_SPREAD = 15f
    private const val HIT_CIRCLE_RADIUS = 0.5

    /** A right click item with its label and, once known, the [path] it hits along. */
    private class Use(val ids: Set<String>, val label: String, val color: Color, val lethality: Boolean = false, val path: (LocalPlayer) -> List<Flight> = { emptyList() })

    private val uses = listOf(
        Use(RendItems.AOTS, "AOTS", Colors.MINECRAFT_RED, lethality = true) { listOf(flight(it, AOTS_RANGE, Colors.MINECRAFT_RED)) },
        Use(RendItems.FLAY, "Flay", Colors.MINECRAFT_RED, lethality = true) { listOf(flayArc(it)) },
        Use(RendItems.PITCHFORK, "Pitchfork", Colors.MINECRAFT_RED, lethality = true) { player ->
            val from = player.position().add(0.0, PITCHFORK_HEIGHT, 0.0)
            listOf(-PITCHFORK_SPREAD, 0f, PITCHFORK_SPREAD).map {
                // Goes through walls
                val to = from.add(Vec3.directionFromRotation(player.xRot, player.yRot + it).scale(PITCHFORK_RANGE))
                Flight(listOf(from, to), false, Colors.MINECRAFT_RED, AABB(to, to).inflate(PITCHFORK_HIT_SIZE))
            }
        },
        Use(RendItems.ICE_SPRAY, "Ice Spray", Colors.MINECRAFT_AQUA)
    )
    private val PULL_IDS = RendItems.BONEMERANG + RendItems.TERMINATOR

    /** Where you were at [at] (ms), and [tick] server ticks after the throw (null before it). */
    private class Moment(val box: AABB, val at: Long, val tick: Long?)
    private class Spot(val moment: Moment, val label: String, val color: Color, val labelY: Double)
    /** [hitBox] is the area that hits at the end of the path, for items that hit wider than the path itself. */
    private class Flight(val points: List<Vec3>, val blocked: Boolean, val color: Color, val hitBox: AABB? = null)

    private val spots = mutableListOf<Spot>()
    private val flights = mutableListOf<Flight>()
    private var kuudraBox: AABB? = null
    private var zeroAt = 0L          // times are shown relative to this: the cast, or the throw without one
    private var castSeen = false
    private var recordUntil = 0L
    private var throwTick = -1L      // ServerTicks.count at the Bonemerang throw
    private var backboneSeen = false
    private var pulled = false
    private var menuWasOpen = false
    private var lastCommand: Moment? = null
    private var heldBefore: String? = null
    private val lethalityUsed = mutableSetOf<String>()

    private val recording get() = System.currentTimeMillis() < recordUntil
    private val sinceThrow get() = ServerTicks.count - throwTick

    init {
        onSend<ServerboundUseItemPacket> {
            if (hand != InteractionHand.MAIN_HAND) return@onSend
            val player = mc.player ?: return@onSend
            onUse(player, player.mainHandItem.itemId)
        }

        onSend<ServerboundChatCommandPacket> {
            // Any command: only the menu opening tells which one was a loadouts alias
            if (recording) lastCommand = now()
        }

        on<FrameEvent> { if (recording) update() }

        on<RenderExtractEvent> {
            kuudraBox?.let {
                drawStyledBox(it, Colors.MINECRAFT_GOLD, BoxStyle.OUTLINE, false)
                drawText("Kuudra at backbone", it.center, 2f, false)
            }
            for (flight in flights) {
                drawLine(flight.points, flight.color, false)
                flight.hitBox?.let { drawStyledBox(it, flight.color, BoxStyle.OUTLINE, false) }
                if (flight.blocked) drawLine(circleFacingCamera(flight.points.last()), Colors.MINECRAFT_RED, false)
            }
            for (spot in spots) {
                val moment = spot.moment
                val tick = moment.tick?.let { " t$it" }.orEmpty()
                drawStyledBox(moment.box, spot.color, BoxStyle.OUTLINE, false)
                drawText("${spot.label} §7${"%+d".format(moment.at - zeroAt)}ms$tick", Vec3(moment.box.center.x, spot.labelY, moment.box.center.z), 1f, false)
            }
        }

        on<LevelEvent.Load> { clear() }
    }

    override fun onDisable() {
        clear()
        super.onDisable()
    }

    /** Called by MinecraftMixin on every attack click: the Hollow Wand's left click and the pull. */
    fun onLeftClick() {
        if (!enabled) return
        when (mc.player?.mainHandItem?.itemId) {
            in RendItems.HOLLOW_WAND -> onWand("Wand Left", Colors.MINECRAFT_RED)
            // Early pulls show too; later ones are just attacks
            in PULL_IDS -> if (recording && throwTick >= 0 && !pulled) {
                mark("Pull", Colors.MINECRAFT_GREEN)
                pulled = sinceThrow >= BACKBONE_TICKS
            }
        }
    }

    /** The wand usually comes before the cast, so it can start a rend; after a pull it belongs to the next one. */
    private fun onWand(label: String, color: Color) {
        if ((!recording || pulled) && !start()) return
        recordUntil = maxOf(recordUntil, System.currentTimeMillis() + WAND_WINDOW_MS)
        mark(label, color)
    }

    private fun onUse(player: LocalPlayer, id: String) {
        if (RendItems.isRodCast(player)) {
            // A cast while the Bonemerang is still on its way belongs to the same rend
            if (recording && throwTick >= 0 && sinceThrow < BACKBONE_TICKS) return
            // Before the throw it continues what the wand (or an earlier cast) started
            if (!(recording && throwTick < 0) && !start()) return
            castSeen = true
            zeroAt = System.currentTimeMillis()
            recordUntil = zeroAt + WINDOW_MS
            mark("Rod Cast", Colors.WHITE)
            return
        }
        if (id in RendItems.BONEMERANG) {
            // Clicks after the throw are ignored; a throw without a cast starts its own rend
            if (recording && throwTick >= 0) return
            if (!recording && !start()) return
            throwTick = ServerTicks.count
            if (!castSeen) zeroAt = System.currentTimeMillis()
            recordUntil = System.currentTimeMillis() + WINDOW_MS
            mark("Bonemerang Throw", Colors.MINECRAFT_YELLOW)
            flights += flight(player, BONE_RANGE, Colors.MINECRAFT_YELLOW)
            return
        }
        if (id in RendItems.HOLLOW_WAND) return onWand("Wand Right", Colors.MINECRAFT_BLUE)
        if (!recording) return
        val use = uses.firstOrNull { id in it.ids } ?: return
        mark(use.label, use.color)
        if (use.lethality) {
            lethalityUsed += id
            heldBefore = id  // a swap and click in one frame isn't a swap back
        }
        flights += use.path(player)
    }

    private fun start(): Boolean {
        if (kuudraOnly && !(LocationUtils.currentArea == Island.Kuudra && KuudraUtils.phase == 4)) return false
        clear()
        zeroAt = System.currentTimeMillis()
        recordUntil = zeroAt + WINDOW_MS
        return true
    }

    private fun clear() {
        spots.clear()
        flights.clear()
        lethalityUsed.clear()
        kuudraBox = null
        recordUntil = 0L
        castSeen = false
        lastCommand = null
        throwTick = -1L
        backboneSeen = false
        pulled = false
        menuWasOpen = false
        heldBefore = null
    }

    /** The steps that aren't clicks: the backbone, the loadout menu and swapping back to the lethality weapon. */
    private fun update() {
        if (throwTick >= 0 && !backboneSeen && sinceThrow >= BACKBONE_TICKS) {
            backboneSeen = true
            if (showKuudra) kuudraBox = KuudraUtils.kuudraEntity?.takeUnless { it.isRemoved }?.boundingBox
        }

        val menuOpen = mc.gui.screen()?.let { LoadoutAddon.loadoutRegex.containsMatchIn(it.title.string) } == true
        // By title, so every alias, keybind and mod that opens it counts
        if (menuOpen && !menuWasOpen) {
            lastCommand?.takeIf { System.currentTimeMillis() - it.at < MENU_WAIT_MS }?.let { mark("Loadout Command", Colors.MINECRAFT_LIGHT_PURPLE, it) }
            lastCommand = null
            mark("Loadout Menu Opened", Colors.MINECRAFT_LIGHT_PURPLE)
        }
        if (menuWasOpen && !menuOpen) mark("Loadout Menu Closed", Colors.MINECRAFT_DARK_PURPLE)
        menuWasOpen = menuOpen

        val held = mc.player?.mainHandItem?.itemId
        if (held != heldBefore && held in lethalityUsed) {
            uses.firstOrNull { held in it.ids }?.let { mark("Hold ${it.label}", Colors.MINECRAFT_GRAY) }
        }
        heldBefore = held
    }

    /** Outlines your hitbox with its label. Labels of nearby spots are stacked upward. */
    private fun mark(label: String, color: Color, moment: Moment? = now()) {
        val box = moment?.box ?: return
        val stacked = spots.count { it.moment.box.center.distanceToSqr(box.center) < 1.5 * 1.5 }
        spots += Spot(moment, label, color, box.maxY + 0.3 + stacked * 0.3)
    }

    private fun now(): Moment? =
        mc.player?.let { Moment(it.boundingBox, System.currentTimeMillis(), if (throwTick >= 0) sinceThrow else null) }

    /** A straight shot: [range] blocks along the look, or up to the first block in the way. */
    private fun flight(player: LocalPlayer, range: Double, color: Color): Flight {
        val from = player.eyePosition
        val to = from.add(player.lookAngle.scale(range))
        val hit = clip(player, from, to)
        return Flight(listOf(from, hit.location), hit.type != HitResult.Type.MISS, color)
    }

    /** The Flay / Soul Whip arc: along the look plus a rise and fall straight up, up to the first block in the way. */
    private fun flayArc(player: LocalPlayer): Flight {
        val from = player.eyePosition
        val look = player.lookAngle
        val points = mutableListOf(from)
        var blocked = false
        // Every 4th point is smooth enough to draw; the last one is always included
        for (i in (4..<FLAY_LAST_POINT step 4) + FLAY_LAST_POINT) {
            val t = i / 120.0
            val to = from.add(look.scale(12 * t - 1.2 * t * (1 - t) * (1 - 2 * t))).add(0.0, 4.5 * t * (1 - t), 0.0)
            val hit = clip(player, points.last(), to)
            points += hit.location
            blocked = hit.type != HitResult.Type.MISS
            if (blocked) break
        }
        return Flight(points, blocked, Colors.MINECRAFT_RED, points.last().let { AABB(it, it).inflate(FLAY_HIT_SIZE) })
    }

    private fun clip(player: LocalPlayer, from: Vec3, to: Vec3) =
        player.level().clip(ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player))

    private fun circleFacingCamera(center: Vec3): List<Vec3> {
        val normal = mc.gameRenderer.mainCamera().position().subtract(center).normalize()
        val right = normal.cross(if (abs(normal.y) > 0.99) Vec3(1.0, 0.0, 0.0) else Vec3(0.0, 1.0, 0.0)).normalize()
        val up = right.cross(normal)
        return (0..32).map {
            val angle = 2 * PI * it / 32
            center.add(right.scale(cos(angle) * HIT_CIRCLE_RADIUS)).add(up.scale(sin(angle) * HIT_CIRCLE_RADIUS))
        }
    }
}
