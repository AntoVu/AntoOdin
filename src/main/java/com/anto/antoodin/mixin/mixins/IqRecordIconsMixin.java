package com.anto.antoodin.mixin.mixins;

import com.anto.antoodin.features.impl.fixes.CosmeticDisabler;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// IQ adds record-holder icons to chat names here, ignoring its own nick colors toggle.
// Skipped when IQ isn't installed; require = 0 so an IQ update can't crash the game.
@Pseudo
@Mixin(targets = "net.iqaddons.mod.render.text.RecordIcons", remap = false)
public class IqRecordIconsMixin {
    @Inject(method = "decorate(Lnet/minecraft/network/chat/Component;)Lnet/minecraft/network/chat/Component;", at = @At("HEAD"), cancellable = true, require = 0)
    private static void skipRecordIcons(Component message, CallbackInfoReturnable<Component> cir) {
        if (CosmeticDisabler.disableIqNames()) cir.setReturnValue(message);
    }
}
