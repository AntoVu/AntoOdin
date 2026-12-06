package com.anto.antoodin.mixin.mixins;

import com.anto.antoodin.features.impl.anto.ItemCustomizer;
import com.anto.antoodin.utils.GlintTint;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// Worn armor reads its dye and glint here, not through the item model, so Item Customizer's dye and glint need their own hook
@Mixin(EquipmentLayerRenderer.class)
public class EquipmentLayerRendererMixin {
    private static final String RENDER_LAYERS = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)V";

    @ModifyVariable(method = RENDER_LAYERS, at = @At("HEAD"), argsOnly = true)
    private ItemStack customizeArmor(ItemStack stack) {
        return ItemCustomizer.INSTANCE.displayStack(stack);
    }

    @WrapOperation(method = RENDER_LAYERS, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/rendertype/RenderTypes;armorCutoutNoCullGlint(Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/renderer/rendertype/RenderType;"))
    private RenderType tintArmorGlint(Identifier texture, Operation<RenderType> original, @Local(argsOnly = true) ItemStack stack) {
        return GlintTint.tinted(original.call(texture), ItemCustomizer.INSTANCE.glintColor(stack));
    }

    @WrapOperation(method = RENDER_LAYERS, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/rendertype/RenderTypes;trimmedArmorGlint()Lnet/minecraft/client/renderer/rendertype/RenderType;"))
    private RenderType tintTrimGlint(Operation<RenderType> original, @Local(argsOnly = true) ItemStack stack) {
        return GlintTint.tinted(original.call(), ItemCustomizer.INSTANCE.glintColor(stack));
    }
}
