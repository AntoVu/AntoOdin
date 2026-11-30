// Feature idea from NoFrills (GPL-3.0). Written from scratch for AntoOdin, no NoFrills code is used.
// Tracer, name and type filters: idea from skies-starred Ionic (Copyright (c) 2026, Starred, BSD 3-Clause)
package com.anto.antoodin.features.impl.anto

import com.anto.antoodin.utils.Skit
import com.odtheking.odin.clickgui.settings.RenderableSetting.Companion.withDependency
import com.odtheking.odin.clickgui.settings.impl.BooleanSetting
import com.odtheking.odin.clickgui.settings.impl.ColorSetting
import com.odtheking.odin.clickgui.settings.impl.SelectorSetting
import com.odtheking.odin.events.EntityEvent
import com.odtheking.odin.events.EntityInteractEvent
import com.odtheking.odin.events.LevelEvent
import com.odtheking.odin.events.RenderExtractEvent
import com.odtheking.odin.events.core.on
import com.odtheking.odin.features.Module
import com.odtheking.odin.utils.Color
import com.odtheking.odin.utils.itemId
import com.odtheking.odin.utils.noControlCodes
import com.odtheking.odin.utils.render.BoxStyle
import com.odtheking.odin.utils.render.drawStyledBox
import com.odtheking.odin.utils.render.drawText
import com.odtheking.odin.utils.render.drawTracer
import com.odtheking.odin.utils.skyblock.Island
import com.odtheking.odin.utils.skyblock.LocationUtils
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.Pose
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.phys.Vec3
import kotlin.math.max

object CorpseHighlight : Module(
    name = "Corpse Highlight",
    description = "Highlights corpses in Glacite Mineshafts by type.",
    category = Skit.ANTO
) {
    private val hideOpened by BooleanSetting("Hide Opened", true, desc = "Removes the highlight from corpses you've opened.")
    private val renderStyle by SelectorSetting("Render Style", BoxStyle.OUTLINE, desc = "Style of the box.")
    private val depthCheck by BooleanSetting("Depth Check", true, desc = "Disable to see corpses through walls.")
    private val tracer by BooleanSetting("Tracer", false, desc = "Draws a line to each highlighted corpse.")
    private val showName by BooleanSetting("Show Name", false, desc = "Shows the corpse type and distance above it.")
    private val lapis by BooleanSetting("Lapis", true, desc = "Highlights Lapis corpses.")
    private val lapisColor by ColorSetting("Lapis Color", Color(85, 85, 255), true, desc = "Lapis corpses.").withDependency { lapis }
    private val tungsten by BooleanSetting("Tungsten", true, desc = "Highlights Tungsten corpses.")
    private val tungstenColor by ColorSetting("Tungsten Color", Color(170, 170, 170), true, desc = "Tungsten corpses.").withDependency { tungsten }
    private val umber by BooleanSetting("Umber", true, desc = "Highlights Umber corpses.")
    private val umberColor by ColorSetting("Umber Color", Color(255, 170, 0), true, desc = "Umber corpses.").withDependency { umber }
    private val vanguard by BooleanSetting("Vanguard", true, desc = "Highlights Vanguard corpses.")
    private val vanguardColor by ColorSetting("Vanguard Color", Color(255, 85, 255), true, desc = "Vanguard corpses.").withDependency { vanguard }

    // A corpse is an armor stand wearing its type's helmet; key is the item needed to open it
    private enum class Corpse(val helmet: String, val key: String?, val code: String, val shown: () -> Boolean, val color: () -> Color) {
        Lapis("Lapis Armor Helmet", null, "§9", { lapis }, { lapisColor }),
        Tungsten("Mineral Helmet", "TUNGSTEN_KEY", "§7", { tungsten }, { tungstenColor }),
        Umber("Yog Helmet", "UMBER_KEY", "§6", { umber }, { umberColor }),
        Vanguard("Vanguard Helmet", "SKELETON_KEY", "§d", { vanguard }, { vanguardColor })
    }

    private val corpses = HashMap<ArmorStand, Corpse>()
    // By position: a corpse that unloads and reloads comes back as a new entity
    private val opened = HashSet<BlockPos>()

    init {
        // Helmets arrive by equipment packet, on the main thread
        on<EntityEvent.SetItemSlot> { if (slot == EquipmentSlot.HEAD) update(entity) }

        on<EntityEvent.Remove> { corpses.remove(entity) }

        on<LevelEvent.Load> {
            corpses.clear()
            opened.clear()
        }

        // Opening needs the key in your inventory, otherwise the click does nothing
        on<EntityInteractEvent> {
            val corpse = corpses[entity] ?: return@on
            if (corpse.key == null || hasItem(corpse.key)) opened.add(entity.blockPosition())
        }

        on<RenderExtractEvent> {
            if (corpses.isEmpty() || !LocationUtils.isCurrentArea(Island.Mineshaft)) return@on
            val player = mc.player ?: return@on
            corpses.forEach { (stand, corpse) ->
                if (!stand.isAlive || !corpse.shown() || (hideOpened && stand.blockPosition() in opened)) return@forEach
                val box = stand.getDimensions(Pose.STANDING).makeBoundingBox(stand.position()).inflate(0.25, 0.0, 0.25)
                drawStyledBox(box, corpse.color(), renderStyle, depthCheck)
                if (tracer) drawTracer(box.center, corpse.color(), depthCheck)
                if (showName) {
                    val dist = player.distanceTo(stand)
                    drawText("${corpse.code}${corpse.name} §7[${dist.toInt()}m]", Vec3(box.center.x, box.maxY + 0.5, box.center.z), max(1f, dist * 0.05f), depthCheck)
                }
            }
        }
    }

    override fun onEnable() {
        super.onEnable()
        // Equipment only reaches us while enabled, so pick up corpses that already exist
        mc.level?.entitiesForRendering()?.forEach(::update)
    }

    override fun onDisable() {
        super.onDisable()
        corpses.clear()
    }

    private fun update(entity: Entity) {
        if (entity !is ArmorStand || entity.isInvisible) return
        val helmet = entity.getItemBySlot(EquipmentSlot.HEAD).hoverName.string.noControlCodes
        Corpse.entries.firstOrNull { it.helmet == helmet }?.let { corpses[entity] = it } ?: corpses.remove(entity)
    }

    private fun hasItem(id: String): Boolean {
        val inventory = mc.player?.inventory ?: return false
        return (0..35).any { inventory.getItem(it).itemId == id }
    }
}
