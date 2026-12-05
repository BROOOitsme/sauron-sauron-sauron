package dev.eyeofsauron.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import dev.eyeofsauron.EyeConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ShaderInstance;
import org.lwjgl.opengl.GL14;

import java.util.List;

/**
 * HDR rendering for the eyes, done the way game engines do it:
 *
 * <ol>
 *   <li><b>HDR</b> - the scattering halo and the eye are drawn into a floating-point buffer as real
 *   light values (the hottest flame is ~6x brighter than "white", smoke well below 1, the pupil 0).</li>
 *   <li><b>Bloom</b> - a 6-level mip chain: 13-tap downsample (Karis-averaged on the first level so
 *   single hot pixels don't flicker) followed by tent upsampling, each level blended with the next
 *   using a radius weight. The glow is made from the eye's own image, so it carries its streaks.</li>
 *   <li><b>Tone mapping</b> - eye + bloom are mapped to the screen with the ACES filmic curve and
 *   added to the scene in linear space. Highlights roll off to white while keeping their contrast,
 *   so the eye is blindingly bright yet every flame stays visible.</li>
 * </ol>
 */
final class EyeHdrPipeline {
    private static final int BLOOM_LEVELS = 6;
    /** How much each wider bloom level outweighs the sharper one below it (0..1). */
    private static final float BLOOM_RADIUS = 0.78F;

    private static final HdrTarget hdr = new HdrTarget();
    private static final HdrTarget[] mips = new HdrTarget[BLOOM_LEVELS];
    private static boolean unsupported;

    static {
        for (int i = 0; i < BLOOM_LEVELS; i++) mips[i] = new HdrTarget();
    }

    /**
     * Draws the eyes (back-to-front) with full HDR + bloom + tone mapping into {@code main}.
     * Falls back to drawing the eyes directly if the driver can't do float framebuffers.
     */
    static void render(Minecraft mc, RenderTarget main, List<EyeWorldRenderer.VisibleEye> backToFront,
                       Camera camera, float time) {
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        if (unsupported || !allocate(main.width, main.height)) {
            main.bindWrite(true);
            EyeWorldRenderer.drawSprites(buffers, EyeRenderTypes.BODY, backToFront, camera, EyeWorldRenderer.BODY_HALF);
            return;
        }

        // 1. Light into the HDR buffer: halo first (additive), then the eyes over it (premultiplied).
        hdr.clear();
        EyeWorldRenderer.drawSprites(buffers, EyeRenderTypes.GLOW, backToFront, camera, EyeWorldRenderer.GLOW_HALF);
        EyeWorldRenderer.drawSprites(buffers, EyeRenderTypes.BODY, backToFront, camera, EyeWorldRenderer.BODY_HALF);

        // 2. Bloom chain.
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        ShaderInstance down = EyeShaders.bloomDown;
        ShaderInstance up = EyeShaders.bloomUp;
        RenderSystem.disableBlend();
        HdrTarget src = hdr;
        for (int i = 0; i < BLOOM_LEVELS; i++) {
            mips[i].bind();
            down.setSampler("Source", src.texture);
            down.safeGetUniform("SourceTexel").set(1F / src.width, 1F / src.height);
            down.safeGetUniform("FirstPass").set(i == 0 ? 1F : 0F);
            fullscreen(down);
            src = mips[i];
        }
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.CONSTANT_ALPHA, GlStateManager.DestFactor.ONE_MINUS_CONSTANT_ALPHA);
        GL14.glBlendColor(0F, 0F, 0F, BLOOM_RADIUS);
        for (int i = BLOOM_LEVELS - 1; i > 0; i--) {
            mips[i - 1].bind();
            up.setSampler("Source", mips[i].texture);
            up.safeGetUniform("SourceTexel").set(1F / mips[i].width, 1F / mips[i].height);
            fullscreen(up);
        }
        GL14.glBlendColor(0F, 0F, 0F, 0F);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();

        // 3. Tone-mapped composite onto the (freshly copied) scene.
        EyeTargets.captureColor(main);
        main.bindWrite(true);
        ShaderInstance comp = EyeShaders.hdrComposite;
        comp.setSampler("SceneColor", EyeTargets.sceneColor.getColorTextureId());
        comp.setSampler("EyeHDR", hdr.texture);
        comp.setSampler("Bloom", mips[0].texture);
        comp.safeGetUniform("BloomStrength").set(EyeConfig.BLOOM_STRENGTH.get().floatValue());
        comp.safeGetUniform("EyeTime").set(time);
        RenderSystem.colorMask(true, true, true, false); // leave the frame's alpha alone
        fullscreen(comp);
        RenderSystem.colorMask(true, true, true, true);

        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    private static boolean allocate(int w, int h) {
        boolean ok = hdr.ensure(w, h);
        int mw = w, mh = h;
        for (int i = 0; ok && i < BLOOM_LEVELS; i++) {
            mw = Math.max(1, mw / 2);
            mh = Math.max(1, mh / 2);
            ok = mips[i].ensure(mw, mh);
        }
        if (!ok) {
            unsupported = true;
            hdr.destroy();
            for (HdrTarget m : mips) m.destroy();
            LogUtils.getLogger().warn("Eye of Sauron: floating-point framebuffers unavailable, HDR bloom disabled");
        }
        return ok;
    }

    private static void fullscreen(ShaderInstance shader) {
        RenderSystem.setShader(() -> shader);
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        buf.addVertex(-1F, -1F, 0F);
        buf.addVertex(1F, -1F, 0F);
        buf.addVertex(1F, 1F, 0F);
        buf.addVertex(-1F, 1F, 0F);
        BufferUploader.drawWithShader(buf.buildOrThrow());
    }

    private EyeHdrPipeline() {}
}
