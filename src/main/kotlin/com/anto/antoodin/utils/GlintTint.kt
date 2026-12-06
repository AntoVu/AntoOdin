package com.anto.antoodin.utils

import com.anto.antoodin.mixin.accessors.RenderSetupAccessor
import com.anto.antoodin.mixin.accessors.RenderTypeAccessor
import com.anto.antoodin.mixin.accessors.TextureBindingAccessor
import com.mojang.blaze3d.platform.NativeImage
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.renderpearl.api.textures.AddressMode
import com.mojang.renderpearl.api.textures.FilterMode
import com.mojang.renderpearl.api.textures.GpuSampler
import com.odtheking.odin.OdinMod.mc
import net.minecraft.client.renderer.feature.ItemFeatureRenderer
import net.minecraft.client.renderer.rendertype.RenderSetup
import net.minecraft.client.renderer.rendertype.RenderType
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.resources.Identifier
import java.util.IdentityHashMap
import java.util.function.Supplier
import kotlin.math.sqrt

/**
 * Colored enchant glint. MC 26.3 draws the glint in the item's own pass from a `GlintSampler` texture, with no color
 * input, so a colored glint is a render type copy whose glint texture is a recolored copy of vanilla's.
 *
 * Items: the color is tagged onto the submit's tint array ([tag]) and read back when the quads are drawn ([forTints]).
 * Armor: [tinted] is called directly from EquipmentLayerRendererMixin, which has the stack.
 * Render thread only.
 */
object GlintTint {
    private val GLINT_TEXTURES = setOf(ItemFeatureRenderer.ENCHANTED_GLINT_ITEM, ItemFeatureRenderer.ENCHANTED_GLINT_ARMOR)

    // Vanilla's glint .mcmeta has blur on, and the texture scrolls, so it has to repeat
    private val sampler = Supplier<GpuSampler> {
        RenderSystem.getSamplerCache().getSampler(AddressMode.REPEAT, AddressMode.REPEAT, FilterMode.LINEAR, FilterMode.LINEAR, false)
    }

    private val renderTypes = HashMap<RenderType, HashMap<Int, RenderType>>()
    private val textures = HashMap<Identifier, HashMap<Int, Identifier>>()
    private val identities = HashMap<Int, String>()

    // Tint arrays of this frame's tagged submits; cleared every frame by ItemCustomizer
    private val tagged = IdentityHashMap<IntArray, Int>()

    /** Returns a private copy of [tints] remembered with [rgb], or [tints] itself when there's no color (-1). */
    @JvmStatic
    fun tag(tints: IntArray, rgb: Int): IntArray {
        if (rgb < 0) return tints
        return tints.copyOf().also { tagged[it] = rgb }
    }

    @JvmStatic
    fun forTints(type: RenderType, tints: IntArray): RenderType = tagged[tints]?.let { tinted(type, it) } ?: type

    /** GUI icon cache key element for a glint color. */
    @JvmStatic
    fun identity(rgb: Int): String = identities.getOrPut(rgb) { "antoodin:glint/%06x".format(rgb) }

    fun newFrame() {
        if (tagged.isNotEmpty()) tagged.clear()
    }

    /** [type] with its glint texture recolored to [rgb], or [type] itself for -1. */
    @JvmStatic
    fun tinted(type: RenderType, rgb: Int): RenderType {
        if (rgb < 0) return type
        return renderTypes.getOrPut(type) { HashMap() }.getOrPut(rgb) { copy(type, rgb) }
    }

    private fun copy(type: RenderType, rgb: Int): RenderType {
        val accessor = type as RenderTypeAccessor
        val state = accessor.antoodin_getState() as RenderSetupAccessor
        val builder = RenderSetup.builder(type.pipeline())
        var found = false
        for ((name, value) in state.antoodin_getTextures()) {
            val binding = value as TextureBindingAccessor
            val location = binding.antoodin_getLocation()
            if (location in GLINT_TEXTURES) {
                builder.withTexture(name, texture(location, rgb), sampler)
                found = true
            } else builder.withTexture(name, location, binding.antoodin_getSampler())
        }
        if (!found) return type

        if (state.antoodin_getUseLightmap()) builder.useLightmap()
        if (state.antoodin_getUseOverlay()) builder.useOverlay()
        if (state.antoodin_getAffectsCrumbling()) builder.affectsCrumbling()
        if (state.antoodin_getSortOnUpload()) builder.sortOnUpload()
        if (state.antoodin_getForceSolidModelPhase()) builder.withForcedSolidModelPhase()
        state.antoodin_getOitPipelineSet()?.let { builder.setOitPipelines(it) }
        builder.setLayeringTransform(state.antoodin_getLayeringTransform())
        builder.setTextureTransform(state.antoodin_getTextureTransform())
        val outlineName = state.antoodin_getOutlineTextureName()
        if (outlineName != null) builder.setOutline(state.antoodin_getOutlineProperty(), outlineName)
        else builder.setOutline(state.antoodin_getOutlineProperty())

        return RenderTypeAccessor.antoodin_create(accessor.antoodin_getName() + "_antoodin_tint", builder.createRenderSetup())
    }

    // Vanilla's glint by brightness, recolored. The shader adds glint² to the item, so each channel gets sqrt(color)
    // for the visible glint to come out in [rgb].
    private fun texture(vanilla: Identifier, rgb: Int): Identifier = textures.getOrPut(vanilla) { HashMap() }.getOrPut(rgb) {
        val id = Identifier.fromNamespaceAndPath("antoodin", "glint/${vanilla.path.substringAfterLast('/').substringBefore('.')}_%06x".format(rgb))
        val image = mc.resourceManager.getResource(vanilla).orElseThrow().open().use { NativeImage.read(it) }
        val r = sqrt((rgb shr 16 and 0xFF) / 255f)
        val g = sqrt((rgb shr 8 and 0xFF) / 255f)
        val b = sqrt((rgb and 0xFF) / 255f)
        for (y in 0 until image.height) for (x in 0 until image.width) {
            val pixel = image.getPixel(x, y)
            val brightness = maxOf(pixel shr 16 and 0xFF, pixel shr 8 and 0xFF, pixel and 0xFF)
            image.setPixel(x, y, (pixel and 0xFF000000.toInt()) or
                ((brightness * r).toInt() shl 16) or ((brightness * g).toInt() shl 8) or (brightness * b).toInt())
        }
        mc.textureManager.register(id, DynamicTexture({ "AntoOdin glint" }, image))
        id
    }
}
