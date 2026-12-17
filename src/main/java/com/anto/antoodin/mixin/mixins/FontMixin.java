package com.anto.antoodin.mixin.mixins;

import com.anto.antoodin.features.impl.anto.AntoClickGUI;
import com.anto.antoodin.features.impl.anto.NameChanger;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** GUI font widths while an Odin ClickGUI renders, and renamed text widths, so layout matches the swapped text. */
@Mixin(Font.class)
public class FontMixin {
    @Inject(method = "width(Ljava/lang/String;)I", at = @At("HEAD"), cancellable = true)
    private void guiFontWidth(String text, CallbackInfoReturnable<Integer> cir) {
        int width = AntoClickGUI.width(text);
        if (width >= 0) cir.setReturnValue(width);
    }

    @Inject(method = "width(Lnet/minecraft/network/chat/FormattedText;)I", at = @At("HEAD"), cancellable = true)
    private void guiFontWidth(FormattedText text, CallbackInfoReturnable<Integer> cir) {
        int width = AntoClickGUI.width(text.getString());
        if (width < 0) width = NameChanger.width((Font) (Object) this, text);
        if (width >= 0) cir.setReturnValue(width);
    }

    @Inject(method = "width(Lnet/minecraft/util/FormattedCharSequence;)I", at = @At("HEAD"), cancellable = true)
    private void guiFontWidth(FormattedCharSequence text, CallbackInfoReturnable<Integer> cir) {
        int width = AntoClickGUI.width(text);
        if (width >= 0) cir.setReturnValue(width);
    }
}
