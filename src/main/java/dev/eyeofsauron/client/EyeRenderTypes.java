package dev.eyeofsauron.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;

/**
 * Render types for the eye. Both ignore lighting and fog entirely (their shaders never read the
 * lightmap or fog uniforms), which is what keeps the eye blazing at night, underground, in rain or
 * from across the map.
 */
public final class EyeRenderTypes extends RenderType {
    /** Premultiplied-alpha "over": the HDR eye shader outputs (radiance * coverage, coverage). */
    private static final TransparencyStateShard PREMULTIPLIED = new TransparencyStateShard("eyeofsauron_premultiplied",
            () -> {
                RenderSystem.enableBlend();
                RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                        GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            },
            () -> {
                RenderSystem.disableBlend();
                RenderSystem.defaultBlendFunc();
            });

    /**
     * Light scattering halo, drawn additively into the HDR buffer (alpha stays 0, so it adds light
     * without covering anything). No depth test: the HDR buffer has no depth; the shader fades
     * against a copy of the scene depth instead.
     */
    public static final RenderType GLOW = create("eyeofsauron_glow",
            DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 1536, false, false,
            CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> EyeShaders.glow))
                    .setTransparencyState(ADDITIVE_TRANSPARENCY)
                    .setDepthTestState(NO_DEPTH_TEST)
                    .setCullState(NO_CULL)
                    .setLightmapState(NO_LIGHTMAP)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    /** The flaming eye as HDR light, premultiplied, so the black pupil really covers what is behind. */
    public static final RenderType BODY = create("eyeofsauron_body",
            DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 1536, false, true,
            CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> EyeShaders.body))
                    .setTransparencyState(PREMULTIPLIED)
                    .setDepthTestState(NO_DEPTH_TEST)
                    .setCullState(NO_CULL)
                    .setLightmapState(NO_LIGHTMAP)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    /**
     * Light-ray source, drawn only into the off-screen ray mask. Depth-tested against a copy of the
     * scene depth, so anything standing in front of the eye cuts dark shafts into the rays.
     */
    public static final RenderType RAY_SOURCE = create("eyeofsauron_ray_source",
            DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 1536, false, false,
            CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> EyeShaders.raySource))
                    .setTransparencyState(LIGHTNING_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setLightmapState(NO_LIGHTMAP)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    /**
     * Heat haze: re-draws the scene behind the eye with a shimmering offset. Alpha blended so it
     * only replaces the frame where the haze is strong.
     */
    public static final RenderType HAZE = create("eyeofsauron_haze",
            DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 1536, false, false,
            CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> EyeShaders.haze))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setLightmapState(NO_LIGHTMAP)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    private EyeRenderTypes(String n, VertexFormat f, VertexFormat.Mode m, int s, boolean a, boolean b, Runnable x, Runnable y) {
        super(n, f, m, s, a, b, x, y);
    }
}
