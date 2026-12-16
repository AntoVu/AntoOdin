package com.anto.antoodin.features.impl.anto

import com.anto.antoodin.features.SubFeature
import com.odtheking.odin.clickgui.settings.impl.NumberSetting
import com.odtheking.odin.utils.skyblock.Island
import com.odtheking.odin.utils.skyblock.LocationUtils
import net.minecraft.resources.Identifier
import net.minecraft.sounds.SoundEvents

/**
 * Blaze fireballs play a ghast shoot at volume 10 with a random pitch (recorded with /ao dev soundlog).
 * Vanilla clamps the played volume to 1 (above 1 only widens the hearing range), so the setting replaces the volume
 * instead of scaling it: 10 * 0.5 would still play at full loudness.
 */
object QuieterBlazeFireballs : SubFeature(
    name = "Quieter Blaze Fireballs",
    description = "Turns down the blaze fireball sound anywhere on the Crimson Isle, not just in slayer fights."
) {
    private val fireballVolume by NumberSetting("Fireball Volume", 0.3f, 0.0..1.0, 0.1, desc = "Volume of the fireball sound. 1 is vanilla loudness.")

    /** Called from AbstractSoundInstanceMixin at getVolume RETURN with the requested volume. */
    @JvmStatic
    fun volume(id: Identifier, requested: Float, original: Float): Float =
        if (enabled && requested == 10f && id == SoundEvents.GHAST_SHOOT.location() && LocationUtils.isCurrentArea(Island.CrimsonIsle)) fireballVolume else original
}
