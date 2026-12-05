package dev.eyeofsauron.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.eyeofsauron.EyeBlockEntity;
import dev.eyeofsauron.EyeColor;
import dev.eyeofsauron.EyeConfig;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Draws every loaded eye once the whole level (terrain, entities, clouds, weather) is finished,
 * so clouds and rain never paint over it. Still depth-tested, so things in front hide it.
 *
 * <p>Per frame: copy scene colour/depth ({@link EyeTargets}) → heat haze → coloured light and
 * light rays ({@link EyeLightPass}) → the eye in HDR with bloom and filmic tone mapping
 * ({@link EyeHdrPipeline}).
 *
 * <p>Every sprite fades out in a circle well inside its quad and fades softly where it meets
 * terrain (depth-based "soft particles"), so no quad edge is ever visible.
 */
public final class EyeWorldRenderer {
    /** Half-size of the eye quad. The flames fade before the edge, so the eye reads as ~3.75 blocks. */
    public static final float BODY_HALF = 2.3F;
    /** Half-size of the light-scattering halo (it reaches ~7 blocks from the eye). */
    public static final float GLOW_HALF = 7.0F;
    /** Half-size of the light-ray source sprite (drawn into the ray mask only). */
    public static final float RAY_HALF = 4.5F;
    /** Half-size of the heat-haze sprite. */
    public static final float HAZE_HALF = 3.4F;

    public record VisibleEye(Vec3 centre, EyeColor color, int seed, double distSq) {}

    public static void onRenderStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !shadersReady()) return;

        Camera camera = event.getCamera();
        Vec3 camPos = camera.getPosition();
        List<VisibleEye> eyes = new ArrayList<>();
        for (EyeBlockEntity be : new ArrayList<>(EyeBlockEntity.CLIENT_EYES)) {
            if (be.isRemoved() || be.getLevel() != mc.level) continue;
            Vec3 c = Vec3.atCenterOf(be.getBlockPos());
            int seed = (int) (be.getBlockPos().asLong() * 0x9E3779B97F4A7C15L >>> 56) & 0xFF;
            eyes.add(new VisibleEye(c, be.color(), seed, c.distanceToSqr(camPos)));
        }
        if (eyes.isEmpty()) return;
        eyes.sort(Comparator.comparingDouble(VisibleEye::distSq)); // nearest first

        Frustum frustum = event.getFrustum();
        List<VisibleEye> onScreen = new ArrayList<>();
        for (VisibleEye e : eyes) {
            if (frustum == null || frustum.isVisible(new AABB(e.centre(), e.centre()).inflate(Math.max(GLOW_HALF, RAY_HALF)))) {
                onScreen.add(e);
            }
        }
        boolean light = EyeConfig.COLORED_LIGHT.get();
        boolean rays = EyeConfig.GOD_RAYS.get();
        if (onScreen.isEmpty() && !light) return;

        RenderTarget main = mc.getMainRenderTarget();
        Matrix4fStack mv = RenderSystem.getModelViewStack();
        mv.pushMatrix();
        mv.set(event.getModelViewMatrix());
        RenderSystem.applyModelViewMatrix();
        try {
            EyeTargets.capture(main);
            float time = (float) ((Util.getNanos() / 1.0e9) % 3600.0);
            prepareSpriteShaders(time);

            List<VisibleEye> backToFront = onScreen.reversed(); // far-to-near for blending
            MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
            if (EyeConfig.HEAT_HAZE.get()) {
                drawSprites(buffers, EyeRenderTypes.HAZE, backToFront, camera, HAZE_HALF);
            }
            if (light || rays) {
                EyeLightPass.run(mc, main, eyes, camera, event.getModelViewMatrix(), event.getProjectionMatrix(), time);
            }
            if (!backToFront.isEmpty()) {
                EyeHdrPipeline.render(mc, main, backToFront, camera, time);
            }
        } finally {
            main.bindWrite(true);
            mv.popMatrix();
            RenderSystem.applyModelViewMatrix();
        }
    }

    private static boolean shadersReady() {
        return EyeShaders.body != null && EyeShaders.glow != null && EyeShaders.haze != null
                && EyeShaders.raySource != null && EyeShaders.lightComposite != null
                && EyeShaders.bloomDown != null && EyeShaders.bloomUp != null && EyeShaders.hdrComposite != null;
    }

    private static void prepareSpriteShaders(float time) {
        int depth = EyeTargets.sceneDepth.getDepthTextureId();
        for (ShaderInstance s : new ShaderInstance[]{EyeShaders.body, EyeShaders.glow, EyeShaders.haze, EyeShaders.raySource}) {
            s.setSampler("SceneDepth", depth);
            s.safeGetUniform("EyeTime").set(time);
            s.safeGetUniform("ViewSize").set((float) EyeTargets.width(), (float) EyeTargets.height());
        }
        EyeShaders.haze.setSampler("SceneColor", EyeTargets.sceneColor.getColorTextureId());
        EyeShaders.glow.safeGetUniform("GlowBrightness").set(EyeConfig.GLOW_BRIGHTNESS.get().floatValue());
        EyeShaders.body.safeGetUniform("Exposure").set(EyeConfig.EYE_BRIGHTNESS.get().floatValue());
    }

    /** Camera-facing quads of the given half-size, one per eye, flushed immediately. */
    static void drawSprites(MultiBufferSource.BufferSource buffers, RenderType type, List<VisibleEye> eyes,
                            Camera camera, float half) {
        if (eyes.isEmpty()) return;
        Vec3 cam = camera.getPosition();
        Quaternionf rot = camera.rotation();
        VertexConsumer vc = buffers.getBuffer(type);
        Matrix4f m = new Matrix4f();
        for (VisibleEye e : eyes) {
            m.translation((float) (e.centre().x - cam.x), (float) (e.centre().y - cam.y), (float) (e.centre().z - cam.z))
                    .rotate(rot);
            int r = (int) (e.color().r() * 255), g = (int) (e.color().g() * 255), b = (int) (e.color().b() * 255);
            int a = e.seed();
            vc.addVertex(m, -half, -half, 0).setUv(0, 0).setColor(r, g, b, a);
            vc.addVertex(m, half, -half, 0).setUv(1, 0).setColor(r, g, b, a);
            vc.addVertex(m, half, half, 0).setUv(1, 1).setColor(r, g, b, a);
            vc.addVertex(m, -half, half, 0).setUv(0, 1).setColor(r, g, b, a);
        }
        buffers.endBatch(type);
    }

    private EyeWorldRenderer() {}
}
