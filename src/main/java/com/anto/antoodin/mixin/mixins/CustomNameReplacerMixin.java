package com.anto.antoodin.mixin.mixins;

import com.anto.antoodin.features.impl.fixes.CosmeticDisabler;
import com.odtheking.odin.features.impl.render.CustomNameReplacer;
import net.minecraft.network.chat.FormattedText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Odin's FontMixin routes all text through these; returning the input unchanged skips dev name replacement. */
@Mixin(value = CustomNameReplacer.class, remap = false)
public class CustomNameReplacerMixin {
    @Inject(method = "replaceStringIfNeeded", at = @At("HEAD"), cancellable = true)
    private static void keepString(String text, CallbackInfoReturnable<String> cir) {
        if (CosmeticDisabler.disableOdinNames()) cir.setReturnValue(text);
    }

    @Inject(method = "replaceMeasuredText", at = @At("HEAD"), cancellable = true)
    private static void keepMeasured(FormattedText text, CallbackInfoReturnable<FormattedText> cir) {
        if (CosmeticDisabler.disableOdinNames()) cir.setReturnValue(text);
    }

    @Inject(method = "replaceTextIfNeeded", at = @At("HEAD"), cancellable = true)
    private static void keepText(FormattedText text, CallbackInfoReturnable<FormattedText> cir) {
        if (CosmeticDisabler.disableOdinNames()) cir.setReturnValue(text);
    }
}
