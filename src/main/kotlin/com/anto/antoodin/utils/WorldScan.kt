package com.anto.antoodin.utils

import com.odtheking.odin.OdinMod.mc
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.chunk.status.ChunkStatus

/** Every block entity in loaded chunks within [radius] chunks of the player (block entities have no add event). */
inline fun forBlockEntitiesAround(radius: Int, action: (BlockEntity) -> Unit) {
    val level = mc.level ?: return
    val player = mc.player ?: return
    val cx = player.blockX shr 4
    val cz = player.blockZ shr 4
    for (x in cx - radius..cx + radius) for (z in cz - radius..cz + radius) {
        val chunk = level.chunkSource.getChunk(x, z, ChunkStatus.FULL, false) ?: continue
        chunk.blockEntities.values.forEach(action)
    }
}

/** Client ticks after an area change to mark sections dirty again: Sodium skips sections still on their first build. */
val LATE_REBUILD_TICKS = intArrayOf(20, 100)
