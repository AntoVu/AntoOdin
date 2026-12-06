package com.anto.antoodin.mixin.mixins;

import com.anto.antoodin.interfaces.GlintColorHolder;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Holds Item Customizer's glint color from appendItemLayers (ItemModelResolverMixin) until the layers submit (LayerRenderStateMixin)
@Mixin(ItemStackRenderState.class)
public class ItemStackRenderStateMixin implements GlintColorHolder {
    @Unique
    private int antoodin$glintColor = -1;

    @Override
    public int antoodin$getGlintColor() {
        return antoodin$glintColor;
    }

    @Override
    public void antoodin$setGlintColor(int rgb) {
        antoodin$glintColor = rgb;
    }

    @Inject(method = "clear", at = @At("HEAD"))
    private void resetGlintColor(CallbackInfo ci) {
        antoodin$glintColor = -1;
    }
}
