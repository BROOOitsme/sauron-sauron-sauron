package dev.eyeofsauron.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

/**
 * A colour-only framebuffer with a 16-bit floating point (RGBA16F) texture, so it can hold light
 * values far above 1.0. Vanilla {@code RenderTarget}s are 8-bit and clip at 1.0, which is what
 * made bright light lose all texture before. All GL calls go through {@link GlStateManager} so
 * Minecraft's state cache stays correct.
 */
final class HdrTarget {
    int fbo = -1;
    int texture = -1;
    int width;
    int height;

    /** (Re)allocates at the given size if needed. Returns false if the driver refused the format. */
    boolean ensure(int w, int h) {
        w = Math.max(1, w);
        h = Math.max(1, h);
        if (fbo != -1 && w == width && h == height) return true;
        destroy();
        width = w;
        height = h;

        texture = TextureUtil.generateTextureId();
        GlStateManager._bindTexture(texture);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GlStateManager._texImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA16F, w, h, 0, GL11.GL_RGBA, GL11.GL_FLOAT, null);
        GlStateManager._bindTexture(0);

        fbo = GlStateManager.glGenFramebuffers();
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
        GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texture, 0);
        int status = GlStateManager.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
        if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
            destroy();
            return false;
        }
        return true;
    }

    void bind() {
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
        RenderSystem.viewport(0, 0, width, height);
    }

    void clear() {
        bind();
        RenderSystem.clearColor(0F, 0F, 0F, 0F);
        RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
    }

    void destroy() {
        if (fbo != -1) GlStateManager._glDeleteFramebuffers(fbo);
        if (texture != -1) TextureUtil.releaseTextureId(texture);
        fbo = -1;
        texture = -1;
        width = height = 0;
    }
}
