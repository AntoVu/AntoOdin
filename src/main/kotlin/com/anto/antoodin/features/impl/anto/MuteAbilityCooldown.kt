// Feature idea from Devonian (GPL-3.0). Written from scratch for AntoOdin, no Devonian code is used.
package com.anto.antoodin.features.impl.anto

import com.anto.antoodin.features.SubFeature
import com.anto.antoodin.mixin.accessors.AbstractSoundInstanceAccessor
import com.odtheking.odin.utils.skyblock.LocationUtils
import net.minecraft.client.resources.sounds.SoundInstance
import net.minecraft.sounds.SoundEvents

/** Hypixel's "ability is on cooldown" sound: an enderman teleport at volume 8. */
object MuteAbilityCooldown : SubFeature(
    name = "Mute Ability Cooldown",
    description = "Mutes the ability cooldown sound everywhere in SkyBlock."
) {
    /** Called from SoundManagerMixin at play HEAD. */
    @JvmStatic
    fun shouldMute(sound: SoundInstance): Boolean =
        enabled && LocationUtils.isInSkyblock && sound.identifier == SoundEvents.ENDERMAN_TELEPORT.location() &&
            (sound as? AbstractSoundInstanceAccessor)?.requestedVolume == 8f
}
