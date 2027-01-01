package com.anto.antoodin.mixin.mixins;

import com.anto.antoodin.events.FrameEvent;
import com.anto.antoodin.features.impl.anto.AlphaChiefSolver;
import com.anto.antoodin.features.impl.anto.CPSDisplay;
import com.anto.antoodin.features.impl.anto.FastLeap;
import com.anto.antoodin.features.impl.anto.PearlRefill;
import com.anto.antoodin.features.impl.anto.RelicUtils;
import com.anto.antoodin.features.impl.anto.RendActionSpots;
import com.anto.antoodin.features.impl.anto.UnfocusedTweaks;
import com.anto.antoodin.features.impl.odinclient.Highlight;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class MinecraftMixin {
    // Once per frame, before this frame's ticks: drives Humanize's off-tick actions
    @Inject(method = "runTick", at = @At("HEAD"))
    private void onFrame(boolean advanceGameTime, CallbackInfo ci) {
        FrameEvent.fire();
    }

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void onLeftClick(CallbackInfoReturnable<Boolean> cir) {
        // Fast Leap swallows the click (no swing, attack or block break) and opens the leap menu instead
        if (FastLeap.INSTANCE.onLeftClick()) {
            cir.setReturnValue(false);
            return;
        }
        CPSDisplay.INSTANCE.onLeftClick();
        RendActionSpots.INSTANCE.onLeftClick();
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void onContinueAttack(boolean down, CallbackInfo ci) {
        if (FastLeap.INSTANCE.blocksAttack()) ci.cancel();
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void onRightClick(CallbackInfo ci) {
        if (RelicUtils.shouldBlockUse()) {
            ci.cancel();
            return;
        }
        CPSDisplay.INSTANCE.onRightClick();
        PearlRefill.INSTANCE.onRightClick();
    }

    // Highlight (C) Glow style: forced here, not in EntityRenderer, so EntityCulling (which asks this method) keeps glowing entities visible through walls
    @ModifyReturnValue(method = "shouldEntityAppearGlowing", at = @At("RETURN"))
    private boolean forceGlow(boolean original, Entity entity) {
        return original || Highlight.glowColor(entity) != null || AlphaChiefSolver.glowColor(entity) != null;
    }

    // renderFrame skips the frame limiter for limits of 260+ (Sodium's "Unlimited"); FPS Cap goes past that
    @ModifyConstant(method = "renderFrame", constant = @Constant(intValue = 260))
    private int fpsCapLimit(int original) {
        return UnfocusedTweaks.capOn() ? Integer.MAX_VALUE : original;
    }
}
