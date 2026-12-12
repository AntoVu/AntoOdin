// Taken from OdinFabric (Copyright (c) 2023-2025, odtheking, BSD 3-Clause)
// Implementation based on skies-starred OdinClient (Copyright (c) 2026, Starred, BSD 3-Clause)
package com.anto.antoodin.features.impl.odinclient

import com.anto.antoodin.utils.Skit
import com.odtheking.odin.clickgui.settings.RenderableSetting.Companion.withDependency
import com.odtheking.odin.clickgui.settings.impl.BooleanSetting
import com.odtheking.odin.clickgui.settings.impl.ColorSetting
import com.odtheking.odin.clickgui.settings.impl.NumberSetting
import com.odtheking.odin.events.EntityEvent
import com.odtheking.odin.events.LevelEvent
import com.odtheking.odin.events.MessageEvent
import com.odtheking.odin.events.RenderExtractEvent
import com.odtheking.odin.events.core.on
import com.odtheking.odin.features.Module
import com.odtheking.odin.features.impl.dungeon.map.DungeonScan
import com.odtheking.odin.features.impl.dungeon.map.tile.DoorType
import com.odtheking.odin.features.impl.dungeon.map.tile.DungeonDoor
import com.odtheking.odin.features.impl.dungeon.map.tile.DungeonRoom
import com.odtheking.odin.features.impl.dungeon.map.tile.RoomType
import com.odtheking.odin.utils.Color
import com.odtheking.odin.utils.Color.Companion.withAlpha
import com.odtheking.odin.utils.Colors
import com.odtheking.odin.utils.alert
import com.odtheking.odin.utils.equalsOneOf
import com.odtheking.odin.utils.render.BoxStyle
import com.odtheking.odin.utils.render.drawStyledBox
import com.odtheking.odin.utils.render.drawTracer
import com.odtheking.odin.utils.skyblock.dungeon.DungeonClass
import com.odtheking.odin.utils.skyblock.dungeon.DungeonUtils
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3

object DoorHighlight : Module(
    name = "Door Highlight",
    description = "Highlights wither, blood and other doors and keys in dungeons.",
    category = Skit.DUNGEON
) {
    private val announceKeySpawn by BooleanSetting("Announce Key Spawn", true, desc = "Announces when a key is spawned.")
    private val doorHighlightColor by ColorSetting("Door Highlight Color", Colors.MINECRAFT_RED.withAlpha(0.8f), true, desc = "Color for locked doors.")
    private val openableColor by ColorSetting("Openable Door Color", Colors.MINECRAFT_GREEN.withAlpha(0.8f), true, desc = "Color for doors that can be opened with a held key.")
    private val witherColor by ColorSetting("Wither Color", Colors.BLACK.withAlpha(0.8f), true, desc = "The color of the box.")
    private val bloodColor by ColorSetting("Blood Color", Colors.MINECRAFT_RED.withAlpha(0.8f), true, desc = "The color of the box.")
    private val depthCheck by BooleanSetting("Depth check", true, desc = "Disable depth check to enable ESP.")
    private val lineToDoor by BooleanSetting("Line to Door", false, desc = "Draws a line to the next closed wither door (the one leading out of explored rooms), or the blood door once no wither doors are left.")
    private val witherLineColor by ColorSetting("Wither Line Color", Colors.WHITE, true, desc = "The color of the line to a wither door.").withDependency { lineToDoor }
    private val bloodLineColor by ColorSetting("Blood Line Color", Colors.MINECRAFT_RED, true, desc = "The color of the line to the blood door.").withDependency { lineToDoor }
    private val lineThickness by NumberSetting("Line Thickness", 3f, 1.0..10.0, 0.5f, desc = "The thickness of the line.").withDependency { lineToDoor }
    private val lineAllClasses by BooleanSetting("Line on All Classes", true, desc = "Draws the line whatever your class. Off picks classes below.").withDependency { lineToDoor }
    // One toggle per class, shown with Line on All Classes off
    private val lineClasses = listOf(DungeonClass.ARCHER, DungeonClass.BERSERK, DungeonClass.HEALER, DungeonClass.MAGE, DungeonClass.TANK).associateWith { clazz ->
        val name = clazz.name.lowercase().replaceFirstChar { it.uppercase() }
        registerSetting(BooleanSetting("Line as $name", true, desc = "Draws the line when you're $name.").withDependency { lineToDoor && !lineAllClasses })
    }
    private val highlightOtherDoors by BooleanSetting("Highlight Other Doors", false, desc = "Highlights the normal doors between rooms (and the blood door once it's opened).")
    private val otherDoorColor by ColorSetting("Other Door Color", Colors.MINECRAFT_GRAY.withAlpha(0.6f), true, desc = "Color for other doors.").withDependency { highlightOtherDoors }
    private val otherDoorsCurrentRoomOnly by BooleanSetting("Current Room Only", true, desc = "Only highlights the other doors of the room you're in. Off highlights every other door on the map.").withDependency { highlightOtherDoors }

    private var currentKey: KeyType? = null
    private var witherKeys = 0
    private var bloodKey = false
    private var bloodOpened = false

    private val witherKeyObtainRegex = Regex("^(\\[[^]]*?])? ?(\\w{1,16}) has obtained Wither Key!?$")
    private val witherKeyPickedUpRegex = Regex("^A Wither Key was picked up!$")
    private val witherDoorOpenRegex = Regex("^(\\[[^]]*?])? ?(\\w{1,16}) opened a WITHER door!$")
    private val bloodKeyObtainRegex = Regex("^(\\[[^]]*?])? ?(\\w{1,16}) has obtained Blood Key!$")
    private val bloodKeyPickedUpRegex = Regex("^A Blood Key was picked up!$")
    private val bloodDoorOpenRegex = Regex("^The BLOOD DOOR has been opened!$")

    init {
        on<MessageEvent.Chat> {
            if (!DungeonUtils.inClear) return@on
            when {
                witherKeyObtainRegex.matches(message) || witherKeyPickedUpRegex.matches(message) -> witherKeys++
                witherDoorOpenRegex.matches(message) -> witherKeys = (witherKeys - 1).coerceAtLeast(0)
                bloodKeyObtainRegex.matches(message) || bloodKeyPickedUpRegex.matches(message) -> bloodKey = true
                bloodDoorOpenRegex.matches(message) -> { bloodKey = false; bloodOpened = true }
            }
        }

        on<EntityEvent.SetData> {
            if (!DungeonUtils.inClear) return@on
            val entity = entity as? ArmorStand ?: return@on
            if (currentKey?.entity == entity) return@on
            currentKey = KeyType.entries.find { it.displayName == entity.name.string } ?: return@on
            currentKey?.entity = entity

            if (announceKeySpawn) alert("§${currentKey?.colorCode}${entity.name.string}§7 spawned!")
        }

        on<RenderExtractEvent> {
            if (!DungeonUtils.inClear) return@on
            val playerPos = mc.player?.position()
            var target: DungeonDoor? = null
            var targetRank = Int.MAX_VALUE
            var targetDist = Double.MAX_VALUE
            // Null with Current Room Only on means no other doors are drawn (e.g. standing in a hallway gap)
            // Class not known yet (EMPTY) counts as allowed
            val showLine = lineToDoor && (lineAllClasses || lineClasses[DungeonUtils.currentDungeonPlayer.clazz]?.value != false)
            val otherDoorRoom =if (highlightOtherDoors && otherDoorsCurrentRoomOnly) playerRoom() else null

            DungeonScan.doors.forEach { (_, door) ->
                val box = AABB(door.worldX - 1.0, 69.0, door.worldZ - 1.0, door.worldX + 2.0, 73.0, door.worldZ + 2.0)

                // Normal and fairy doors, plus opened wither (retyped by the map scan) and blood doors
                if (!door.type.equalsOneOf(DoorType.Wither, DoorType.Blood) || (door.type == DoorType.Blood && bloodOpened)) {
                    if (highlightOtherDoors && (!otherDoorsCurrentRoomOnly || (otherDoorRoom != null && door.touches(otherDoorRoom))))
                        drawStyledBox(box, otherDoorColor, BoxStyle.FILLED_OUTLINE, false)
                    return@forEach
                }

                val isOpenable = when (door.type) {
                    DoorType.Wither -> witherKeys > 0
                    DoorType.Blood -> bloodKey
                    else -> false
                }
                drawStyledBox(box, if (isOpenable) openableColor else doorHighlightColor, BoxStyle.FILLED_OUTLINE, false)

                // Same doors as the boxes (the map scan retypes a door once it's opened). The next door is the one
                // between an explored and an unexplored room; doors deeper in (known from a world scan, e.g.
                // Dungeon Map (A)'s hidden rooms) can be closer in a straight line but aren't reachable yet.
                // Rank: next door before deeper ones, wither before blood, then nearest.
                if (!showLine || playerPos == null) return@forEach
                val next = explored(DungeonScan.tiles[door.originTileIndex].room) != explored(DungeonScan.tiles.getOrNull(door.destinationTileIndex)?.room)
                val rank = (if (next) 0 else 2) + (if (door.type == DoorType.Wither) 0 else 1)
                val dist = box.center.distanceToSqr(playerPos)
                if (rank < targetRank || (rank == targetRank && dist < targetDist)) { target = door; targetRank = rank; targetDist = dist }
            }
            target?.let { drawTracer(Vec3(it.worldX + 0.5, 71.0, it.worldZ + 0.5), if (it.type == DoorType.Blood) bloodLineColor else witherLineColor, false, lineThickness) }

            if (currentKey == null || currentKey?.entity == null) return@on
            currentKey?.let { keyType ->
                if (keyType.entity?.isAlive == false) {
                    currentKey = null
                    return@on
                }
                val position = keyType.entity?.position() ?: return@on
                drawStyledBox(AABB.unitCubeFromLowerCorner(position.add(-0.5, 1.0, -0.5)), keyType.color(), BoxStyle.FILLED_OUTLINE, depthCheck)
            }
        }

        on<LevelEvent.Load> {
            currentKey = null
            witherKeys = 0
            bloodKey = false
            bloodOpened = false
        }
    }

    /** The room the player is standing in, from the tile under them if Odin hasn't matched the room yet. */
    private fun playerRoom(): DungeonRoom? {
        DungeonUtils.currentRoom?.let { return it }
        val player = mc.player ?: return null
        val tileX = (player.blockX + 201) shr 5
        val tileZ = (player.blockZ + 201) shr 5
        if (tileX !in 0..5 || tileZ !in 0..5) return null
        return DungeonScan.tiles[tileX + tileZ * 6].room
    }

    private fun DungeonDoor.touches(room: DungeonRoom) =
        DungeonScan.tiles.getOrNull(originTileIndex)?.room === room || DungeonScan.tiles.getOrNull(destinationTileIndex)?.room === room

    /** A room the party has been in: colored on the map, walked into, or the entrance. */
    private fun explored(room: DungeonRoom?) = room != null && (room.mapSeen || room.walkedInto || room.type == RoomType.ENTRANCE)

    private enum class KeyType(val displayName: String, val color: () -> Color, val colorCode: Char) {
        Wither("Wither Key", { witherColor }, '8'),
        Blood("Blood Key", { bloodColor }, 'c');

        var entity: Entity? = null
    }
}
