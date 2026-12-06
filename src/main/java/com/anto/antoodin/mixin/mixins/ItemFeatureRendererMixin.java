package com.anto.antoodin.mixin.mixins;

import com.anto.antoodin.utils.GlintTint;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Swaps the glint render type for a tinted copy when the submit was tagged with a custom glint color
@Mixin(ItemFeatureRenderer.class)
public class ItemFeatureRendererMixin {
    @WrapOperation(method = "prepareMainSubmit", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/model/geometry/BakedQuad$MaterialInfo;itemGlintRenderType()Lnet/minecraft/client/renderer/rendertype/RenderType;"))
    private RenderType tintGlint(BakedQuad.MaterialInfo material, Operation<RenderType> original, @Local(argsOnly = true) ItemFeatureRenderer.Submit submit) {
        return GlintTint.forTints(original.call(material), submit.tintLayers());
    }

    @WrapOperation(method = "prepareMainSubmit", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/model/geometry/BakedQuad$MaterialInfo;itemGlintSpecialRenderType()Lnet/minecraft/client/renderer/rendertype/RenderType;"))
    private RenderType tintSpecialGlint(BakedQuad.MaterialInfo material, Operation<RenderType> original, @Local(argsOnly = true) ItemFeatureRenderer.Submit submit) {
        return GlintTint.forTints(original.call(material), submit.tintLayers());
    }
}
