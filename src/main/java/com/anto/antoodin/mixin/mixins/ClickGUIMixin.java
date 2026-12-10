package com.anto.antoodin.mixin.mixins;

import com.anto.antoodin.features.impl.anto.AntoClickGUI;
import com.odtheking.odin.clickgui.ClickGUI;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Marks Odin ClickGUI renders (Odin's and AntoOdin's), so only their text gets the GUI font. */
@Mixin(value = ClickGUI.class, remap = false)
public class ClickGUIMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void beginFont(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        AntoClickGUI.beginGui();
    }

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void endFont(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        AntoClickGUI.endGui();
    }
}
