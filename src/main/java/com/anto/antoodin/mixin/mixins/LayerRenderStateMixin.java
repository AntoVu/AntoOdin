package com.anto.antoodin.mixin.mixins;

import com.anto.antoodin.interfaces.GlintColorHolder;
import com.anto.antoodin.utils.GlintTint;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

// Tags a glinting layer's tint array with the item's custom glint color; ItemFeatureRendererMixin reads it back when drawing
@Mixin(targets = "net.minecraft.client.renderer.item.ItemStackRenderState$LayerRenderState")
public class LayerRenderStateMixin {
    @Shadow
    @Final
    ItemStackRenderState this$0;

    @Shadow
    private ItemStackRenderState.FoilType foilType;

    @ModifyArg(
        method = "submit",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitItem(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemDisplayContext;III[ILnet/minecraft/client/resources/model/geometry/ItemQuads;Lnet/minecraft/client/renderer/item/ItemStackRenderState$FoilType;)V"),
        index = 5
    )
    private int[] tagGlint(int[] tints) {
        if (foilType == ItemStackRenderState.FoilType.NONE) return tints;
        return GlintTint.tag(tints, ((GlintColorHolder) this$0).antoodin$getGlintColor());
    }
}
