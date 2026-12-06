package com.anto.antoodin.mixin.accessors;

import net.minecraft.client.renderer.oit.OitPipelineSet;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

// Every setting of a render setup, so GlintTint can rebuild it through the public builder. Values are TextureBindingAccessors.
@Mixin(RenderSetup.class)
public interface RenderSetupAccessor {
    @Accessor("oitPipelineSet")
    OitPipelineSet antoodin_getOitPipelineSet();

    @Accessor("textures")
    Map<String, Object> antoodin_getTextures();

    @Accessor("textureTransform")
    TextureTransform antoodin_getTextureTransform();

    @Accessor("outlineProperty")
    RenderSetup.OutlineProperty antoodin_getOutlineProperty();

    @Accessor("outlineTextureName")
    String antoodin_getOutlineTextureName();

    @Accessor("useLightmap")
    boolean antoodin_getUseLightmap();

    @Accessor("useOverlay")
    boolean antoodin_getUseOverlay();

    @Accessor("affectsCrumbling")
    boolean antoodin_getAffectsCrumbling();

    @Accessor("sortOnUpload")
    boolean antoodin_getSortOnUpload();

    @Accessor("layeringTransform")
    LayeringTransform antoodin_getLayeringTransform();

    @Accessor("forceSolidModelPhase")
    boolean antoodin_getForceSolidModelPhase();
}
