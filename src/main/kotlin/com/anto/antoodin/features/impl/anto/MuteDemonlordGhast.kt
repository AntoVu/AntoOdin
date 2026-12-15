package com.anto.antoodin.features.impl.anto

import com.anto.antoodin.features.SubFeature
import com.anto.antoodin.mixin.accessors.AbstractSoundInstanceAccessor
import com.anto.antoodin.utils.SlayerQuest
import com.odtheking.odin.utils.skyblock.Island
import com.odtheking.odin.utils.skyblock.LocationUtils
import net.minecraft.client.resources.sounds.SoundInstance
import net.minecraft.sounds.SoundEvents
import kotlin.math.abs

/** The ghast warn spam during the Inferno Demonlord fight (recorded with /ao dev soundlog): pitch 0.7936508, volume 1. */
object MuteDemonlordGhast : SubFeature(
    name = "Mute Demonlord Ghast",
    description = "Mutes the ghast warn spam while an Inferno Demonlord quest is active."
) {
    /** Called from SoundManagerMixin at play HEAD. The sidebar is only read for a matching sound. */
    @JvmStatic
    fun shouldMute(sound: SoundInstance): Boolean {
        if (!enabled || sound.identifier != SoundEvents.GHAST_WARN.location()) return false
        val acc = sound as? AbstractSoundInstanceAccessor ?: return false
        return abs(acc.requestedPitch - 0.7936508f) < 0.001f && abs(acc.requestedVolume - 1f) < 0.001f &&
            LocationUtils.isCurrentArea(Island.CrimsonIsle) && SlayerQuest.sidebarHas("Inferno Demonlord")
    }
}
