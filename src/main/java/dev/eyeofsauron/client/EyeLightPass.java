package dev.eyeofsauron.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.eyeofsauron.EyeConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/**
 * Screen-space "shader pack" lighting for the eyes, added on top of the finished frame:
 *
 * <ol>
 *   <li><b>Coloured light</b> - the scene depth is turned back into world positions and face
 *   normals, and every surface near an eye is lit in the eye's own colour (sides facing the eye
 *   get the most), instead of Minecraft's plain white block light.</li>
 *   <li><b>Light rays</b> - each eye's light is drawn into an off-screen mask, depth-tested against
 *   the scene so anything in front of it blocks it, then smeared radially away from the eye's
 *   on-screen position (the crepuscular-ray technique shader packs use for the sun). Blockers in
 *   front of the eye cast dark shafts through the coloured rays.</li>
 * </ol>
 *
 * Up to {@link #MAX_LIGHTS} eyes (nearest first) take part. Purely visual, client-only.
 */
public final class EyeLightPass {
    public static final int MAX_LIGHTS = 4;
    /** How far past the screen edge (in screen widths) an eye's rays keep fading out. */
    private static final float RAY_EDGE_FADE = 0.35F;

    static void run(Minecraft mc, RenderTarget main, List<EyeWorldRenderer.VisibleEye> eyes, Camera camera,
                    Matrix4f view, Matrix4f proj, float time) {
        ShaderInstance shader = EyeShaders.lightComposite;
        boolean light = EyeConfig.COLORED_LIGHT.get();
        boolean rays = EyeConfig.GOD_RAYS.get();
        Vec3 cam = camera.getPosition();
        Matrix4f viewProj = new Matrix4f(proj).mul(view);

        List<EyeWorldRenderer.VisibleEye> lights = eyes.subList(0, Math.min(MAX_LIGHTS, eyes.size()));
        List<EyeWorldRenderer.VisibleEye> rayEyes = new ArrayList<>();
        float[][] screen = new float[MAX_LIGHTS][4];
        for (int i = 0; i < lights.size(); i++) {
            if (!rays) break;
            EyeWorldRenderer.VisibleEye e = lights.get(i);
            Vector4f clip = new Vector4f((float) (e.centre().x - cam.x), (float) (e.centre().y - cam.y),
                    (float) (e.centre().z - cam.z), 1F).mul(viewProj);
            if (clip.w <= 0.05F) continue; // behind the camera
            float u = clip.x / clip.w * 0.5F + 0.5F, v = clip.y / clip.w * 0.5F + 0.5F;
            float outside = Math.max(Math.max(-u, u - 1F), Math.max(-v, v - 1F));
            float fade = 1F - Math.clamp(outside / RAY_EDGE_FADE, 0F, 1F);
            if (fade <= 0F) continue;
            fade = fade * fade * (3F - 2F * fade); // smoothstep
            screen[i] = new float[]{u, v, fade, 1F};
            rayEyes.add(e);
        }
        if (!light && rayEyes.isEmpty()) return;

        // Ray mask: scene depth + the eyes' light sources, occluded by whatever is in front.
        if (!rayEyes.isEmpty()) {
            EyeTargets.rayMask.copyDepthFrom(main);
            EyeTargets.rayMask.bindWrite(true);
            RenderSystem.clearColor(0F, 0F, 0F, 0F);
            RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
            EyeWorldRenderer.drawSprites(mc.renderBuffers().bufferSource(), EyeRenderTypes.RAY_SOURCE,
                    rayEyes, camera, EyeWorldRenderer.RAY_HALF);
            main.bindWrite(true);
        }

        shader.setSampler("SceneColor", EyeTargets.sceneColor.getColorTextureId());
        shader.setSampler("SceneDepth", EyeTargets.sceneDepth.getDepthTextureId());
        shader.setSampler("RayMask", EyeTargets.rayMask.getColorTextureId());
        shader.safeGetUniform("InvProj").set(new Matrix4f(proj).invert());
        shader.safeGetUniform("InvView").set(new Matrix4f(view).invert());
        shader.safeGetUniform("ViewSize").set((float) EyeTargets.width(), (float) EyeTargets.height());
        shader.safeGetUniform("LightRadius").set(EyeConfig.LIGHT_RADIUS.get().floatValue());
        shader.safeGetUniform("LightStrength").set(light ? EyeConfig.LIGHT_STRENGTH.get().floatValue() : 0F);
        shader.safeGetUniform("RayStrength").set(rayEyes.isEmpty() ? 0F : EyeConfig.RAY_STRENGTH.get().floatValue());
        shader.safeGetUniform("EyeTime").set(time);
        for (int i = 0; i < MAX_LIGHTS; i++) {
            if (i < lights.size()) {
                EyeWorldRenderer.VisibleEye e = lights.get(i);
                float flicker = 0.92F + 0.05F * (float) Math.sin(time * 7.1 + e.seed())
                        + 0.03F * (float) Math.sin(time * 17.3 + e.seed() * 2);
                shader.safeGetUniform("L" + i).set((float) (e.centre().x - cam.x), (float) (e.centre().y - cam.y),
                        (float) (e.centre().z - cam.z), flicker);
                shader.safeGetUniform("C" + i).set(e.color().r(), e.color().g(), e.color().b());
            } else {
                shader.safeGetUniform("L" + i).set(0F, 0F, 0F, 0F);
                shader.safeGetUniform("C" + i).set(0F, 0F, 0F);
            }
            float[] s = screen[i];
            shader.safeGetUniform("S" + i).set(s[0], s[1], s[2], s[3]);
        }

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE);
        RenderSystem.setShader(() -> shader);
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        buf.addVertex(-1F, -1F, 0F);
        buf.addVertex(1F, -1F, 0F);
        buf.addVertex(1F, 1F, 0F);
        buf.addVertex(-1F, 1F, 0F);
        BufferUploader.drawWithShader(buf.buildOrThrow());
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    private EyeLightPass() {}
}
