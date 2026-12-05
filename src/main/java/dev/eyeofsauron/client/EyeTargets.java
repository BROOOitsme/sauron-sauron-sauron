package dev.eyeofsauron.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * Off-screen copies of the finished frame, taken once per frame before any eye is drawn:
 * <ul>
 *   <li>{@link #sceneColor} - the frame's colour, read by the heat haze and the coloured light;</li>
 *   <li>{@link #sceneDepth} - the frame's depth, read by every eye shader for soft edges where the
 *   eye's sprites meet terrain, and by the coloured light to rebuild world positions;</li>
 *   <li>{@link #rayMask} - scratch target the light-ray sources are drawn into.</li>
 * </ul>
 * Reading from copies avoids sampling the framebuffer we are drawing into.
 */
public final class EyeTargets {
    static TextureTarget sceneColor;
    static TextureTarget sceneDepth;
    static TextureTarget rayMask;

    /** Copies colour and depth of {@code main}; leaves {@code main} bound for writing. */
    static void capture(RenderTarget main) {
        int w = main.width, h = main.height;
        ensure(main, w, h);

        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, sceneColor.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, w, h, 0, 0, w, h, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
        sceneDepth.copyDepthFrom(main);
        main.bindWrite(true);
    }

    /** Re-copies only the colour of {@code main} (after haze/lighting changed it); leaves {@code main} bound. */
    static void captureColor(RenderTarget main) {
        int w = main.width, h = main.height;
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, sceneColor.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, w, h, 0, 0, w, h, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
        main.bindWrite(true);
    }

    static int width() { return sceneColor.width; }
    static int height() { return sceneColor.height; }

    private static void ensure(RenderTarget main, int w, int h) {
        if (sceneColor == null) {
            sceneColor = new TextureTarget(w, h, false, Minecraft.ON_OSX);
            sceneDepth = new TextureTarget(w, h, true, Minecraft.ON_OSX);
            rayMask = new TextureTarget(w, h, true, Minecraft.ON_OSX);
            sceneColor.setFilterMode(GL11.GL_LINEAR);
            rayMask.setFilterMode(GL11.GL_LINEAR);
        }
        // Depth blits need identical depth formats; follow the main target if a mod turned on stencil.
        if (main.isStencilEnabled()) {
            if (!sceneDepth.isStencilEnabled()) sceneDepth.enableStencil();
            if (!rayMask.isStencilEnabled()) rayMask.enableStencil();
        }
        if (sceneColor.width != w || sceneColor.height != h) {
            sceneColor.resize(w, h, Minecraft.ON_OSX);
            sceneDepth.resize(w, h, Minecraft.ON_OSX);
            rayMask.resize(w, h, Minecraft.ON_OSX);
        }
    }

    private EyeTargets() {}
}
