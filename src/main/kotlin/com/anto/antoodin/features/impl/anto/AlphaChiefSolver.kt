// Feature idea from CaribouStonks (LGPL-3.0). Written from scratch for AntoOdin, no CaribouStonks code is used.
package com.anto.antoodin.features.impl.anto

import com.anto.antoodin.features.impl.odinclient.Highlight
import com.anto.antoodin.utils.Skit
import com.odtheking.odin.clickgui.settings.impl.BooleanSetting
import com.odtheking.odin.clickgui.settings.impl.ColorSetting
import com.odtheking.odin.clickgui.settings.impl.SelectorSetting
import com.odtheking.odin.events.EntityEvent
import com.odtheking.odin.events.LevelEvent
import com.odtheking.odin.events.RenderExtractEvent
import com.odtheking.odin.events.TickEvent
import com.odtheking.odin.events.core.on
import com.odtheking.odin.events.core.onReceive
import com.odtheking.odin.features.Module
import com.odtheking.odin.utils.Colors
import com.odtheking.odin.utils.noControlCodes
import com.odtheking.odin.utils.render.drawStyledBox
import com.odtheking.odin.utils.render.drawTracer
import com.odtheking.odin.utils.renderBoundingBox
import com.odtheking.odin.utils.renderPos
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityTypes
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.phys.Vec3
import net.minecraft.world.scores.DisplaySlot
import net.minecraft.world.scores.PlayerTeam

/**
 * Tier V Sven turns invisible and possesses one of its four Alpha Chiefs. Its name tag keeps floating over the
 * possessed chief, and SOUL particles puff on it. The target is the chief under the name tag once it has stayed
 * nearest for a few ticks, or straight away when a SOUL puff lands on it.
 */
object AlphaChiefSolver : Module(
    name = "Alpha Chief Solver",
    description = "Sven Packmaster T5: highlights the Alpha Chief the boss is possessing.",
    category = Skit.SKYBLOCK
) {
    private val color by ColorSetting("Color", Colors.MINECRAFT_GREEN, true, desc = "Color of the highlight.")
    // Same styles as Highlight (C)
    private val renderStyle by SelectorSetting("Render Style", Highlight.Style.GLOW, desc = "Box style, or Minecraft's glow outline.")
    private val tracer by BooleanSetting("Tracer", true, desc = "Draws a line to the target.")
    private val depthCheck by BooleanSetting("Depth Check", false, desc = "Hides the box and tracer behind walls. Glow always shows through walls.")
    private val targetBoss by BooleanSetting("Target Boss", true, desc = "Highlights the boss itself while it isn't possessing a chief.")

    private val chiefNames = listOf("Warrior Wolf", "Ranger Wolf", "Howling Wolf", "Explosive Wolf")
    private const val SWITCH_TICKS = 3

    // Your own fight only: name tag stand -> the mob under it
    private val chiefs = HashMap<ArmorStand, LivingEntity>()
    private var bossStand: ArmorStand? = null
    private var boss: Entity? = null
    private var target: Entity? = null
    private var pending: Entity? = null
    private var pendingTicks = 0
    private var inQuest = false
    private var ticks = 0

    // Read on the netty thread by the particle handler
    @Volatile private var possessing = false
    @Volatile private var soulPuff: Vec3? = null

    init {
        on<EntityEvent.SetData> { if (inQuest) update(entity) }

        on<EntityEvent.Remove> { chiefs.remove(entity) }

        on<TickEvent.End> {
            // The sidebar only needs a look every second; stands already loaded are picked up when the quest starts
            if (ticks++ % 20 == 0 && inQuest != inSvenFiveQuest()) {
                inQuest = !inQuest
                reset()
                if (inQuest) mc.level?.entitiesForRendering()?.forEach(::update)
            }
            if (inQuest) tick()
        }

        // SOUL puffs of count 2 land on the possessed chief (other counts are something else)
        onReceive<ClientboundLevelParticlesPacket> {
            if (possessing && count == 2 && particle.type == ParticleTypes.SOUL) soulPuff = Vec3(x, y, z)
        }

        on<RenderExtractEvent> {
            val target = target?.takeIf { it.isAlive } ?: return@on
            renderStyle.box?.let { drawStyledBox(target.renderBoundingBox, color, it, depthCheck) }
            if (tracer) drawTracer(target.renderPos.add(0.0, target.bbHeight / 2.0, 0.0), color, depthCheck, 4f)
        }

        on<LevelEvent.Load> {
            inQuest = false
            reset()
        }
    }

    override fun onDisable() {
        super.onDisable()
        inQuest = false
        reset()
    }

    // Glow color for EntityRendererMixin and MinecraftMixin, called per entity per frame: lookups only
    @JvmStatic
    fun glowColor(entity: Entity): Int? = if (enabled && renderStyle == Highlight.Style.GLOW && target === entity) color.rgba else null

    private fun tick() {
        chiefs.entries.removeIf { (stand, body) -> stand.isRemoved || !body.isAlive }
        val stand = bossStand?.takeIf { !it.isRemoved } ?: return run { target = null }
        val boss = boss?.takeIf { !it.isRemoved } ?: bodyUnder(stand, wolfOnly = true)?.also { boss = it } ?: return

        possessing = boss.isInvisible
        if (!possessing) {
            target = if (targetBoss) boss else null
            pending = null
            return
        }
        if (target === boss || (target as? LivingEntity)?.let(::stunned) == true) target = null

        val puff = soulPuff?.also { soulPuff = null }
        puff?.let { nearestChief(it, 2.0, flat = false) }?.let {
            target = it
            pending = null
            return
        }

        // Switch only once the same chief has stayed nearest for a few ticks, so the target doesn't flicker
        val near = nearestChief(stand.position(), 1.5, flat = true) ?: return
        if (near === target) return
        if (near === pending) pendingTicks++ else { pending = near; pendingTicks = 1 }
        if (pendingTicks >= SWITCH_TICKS) target = near
    }

    // Called for every stand whose name changes. A "Spawned by: <you>" stand can arrive after the name stand, so it checks its neighbors too
    private fun update(entity: Entity) {
        if (entity !is ArmorStand || !entity.hasCustomName()) return
        val me = mc.user.name
        val stands = if (me in entity.name.string) neighborStands(entity) else listOf(entity)
        for (stand in stands) {
            val name = stand.name.string.noControlCodes
            val isBoss = "Sven Packmaster" in name || "Packmaster Soul" in name
            if (!isBoss && chiefNames.none { it in name }) continue
            if (stand in chiefs || stand === bossStand || neighborStands(stand).none { me in it.name.string }) continue
            if (isBoss) {
                bossStand = stand
                boss = null
            } else bodyUnder(stand, wolfOnly = false)?.let { chiefs[stand] = it }
        }
    }

    private fun neighborStands(stand: Entity): List<ArmorStand> =
        mc.level?.getEntities(stand, stand.boundingBox.inflate(0.1, 1.5, 0.1)) { it is ArmorStand && it.hasCustomName() }
            ?.filterIsInstance<ArmorStand>().orEmpty()

    private fun bodyUnder(stand: ArmorStand, wolfOnly: Boolean): LivingEntity? {
        val area = stand.boundingBox.inflate(0.0, 1.5, 0.0)
        val level = mc.level ?: return null
        val mobs = if (wolfOnly) level.getEntities(EntityTypes.WOLF, area) { it.isAlive && !it.isBaby }
        else level.getEntities(stand, area) { it is Mob && it.isAlive && it !== boss && it !in chiefs.values }.filterIsInstance<Mob>()
        return mobs.minByOrNull(stand::distanceToSqr)
    }

    // A killed chief sits at 1 health until it comes back and can't be possessed
    private fun stunned(entity: LivingEntity) = entity.health <= 1f

    private fun nearestChief(pos: Vec3, radius: Double, flat: Boolean): LivingEntity? =
        chiefs.values.filter { !stunned(it) }.map { chief ->
            val center = chief.position().add(0.0, chief.bbHeight / 2.0, 0.0)
            val dy = if (flat) 0.0 else center.y - pos.y
            chief to (center.x - pos.x).let { it * it } + (center.z - pos.z).let { it * it } + dy * dy
        }.filter { it.second <= radius * radius }.minByOrNull { it.second }?.first

    private fun inSvenFiveQuest(): Boolean {
        val scoreboard = mc.level?.scoreboard ?: return false
        val objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR) ?: return false
        return scoreboard.listPlayerScores(objective).any { score ->
            val name = score.ownerName().string
            // Hypixel pads sidebar lines with emoji, so compare plain ASCII only
            val line = PlayerTeam.formatNameForTeam(scoreboard.getPlayersTeam(name), Component.literal(name)).string
            "Sven Packmaster V" in line.noControlCodes.filter { it.code in 32..126 }
        }
    }

    private fun reset() {
        chiefs.clear()
        bossStand = null
        boss = null
        target = null
        pending = null
        possessing = false
        soulPuff = null
    }
}
