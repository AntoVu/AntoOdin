package com.anto.antoodin.mixin.mixins;

import com.anto.antoodin.features.impl.noamm.CameraTweaks;
import net.minecraft.client.renderer.fog.environment.BlindnessFogEnvironment;
import net.minecraft.client.renderer.fog.environment.MobEffectFogEnvironment;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// No Blindness: the Blindness fog never applies. Fog only, the effect itself stays on the player.
// isApplicable lives on the shared parent, so Darkness (the other subclass) is left alone.
// Returning null from getMobEffect instead can crash (NoammAddons hit an NPE that way).
@Mixin(MobEffectFogEnvironment.class)
public abstract class MobEffectFogEnvironmentMixin {
    @Inject(method = "isApplicable", at = @At("HEAD"), cancellable = true)
    private void hideBlindness(FogType fogType, Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof BlindnessFogEnvironment && CameraTweaks.shouldHideBlindness()) cir.setReturnValue(false);
    }
}
