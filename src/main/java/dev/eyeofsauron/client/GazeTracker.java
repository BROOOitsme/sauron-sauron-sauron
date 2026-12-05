package dev.eyeofsauron.client;

import dev.eyeofsauron.EyeBlockEntity;
import dev.eyeofsauron.EyeColor;
import dev.eyeofsauron.EyeConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;

/**
 * Client-only. Every tick, checks whether the camera is looking at any loaded eye (any distance,
 * as long as it is within the eye's on-screen size and not hidden behind solid blocks) and eases
 * the effect intensity up or down. Purely visual/audio: nothing is sent to the server and the
 * player is never moved.
 */
public final class GazeTracker {
    /** Eye radius in blocks used for the hit test (the drawn fireball is ~3.75 blocks across). */
    private static final double EYE_RADIUS = 1.7;
    /** Minimum hit cone so a far-away eye that's a few pixels wide can still be "met". */
    private static final double MIN_ANGLE = Math.toRadians(1.2);
    private static final float RISE_PER_TICK = 1F / 50F;   // ~2.5 s to full dread
    private static final float FALL_PER_TICK = 1F / 30F;   // ~1.5 s to fade
    private static final float OVERSTARE_PER_TICK = 1F / 400F; // keeps building slowly past full

    private static float intensity, prevIntensity;
    private static float r = 1F, g = 0.3F, b = 0.05F;
    private static int ticks;
    private static int nextBeat;

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        prevIntensity = intensity;
        ticks++;
        if (level == null || mc.player == null) {
            intensity = prevIntensity = 0;
            return;
        }

        EyeColor target = findGazedEye(mc, level);
        if (target != null) {
            float cap = 1F + 0.5F * EyeConfig.OVERLAY_STRENGTH.get().floatValue();
            intensity = intensity < 1F
                    ? Math.min(1F, intensity + RISE_PER_TICK)
                    : Math.min(cap, intensity + OVERSTARE_PER_TICK);
            float k = 0.15F;
            r = Mth.lerp(k, r, target.r());
            g = Mth.lerp(k, g, target.g());
            b = Mth.lerp(k, b, target.b());
        } else {
            intensity = Math.max(0F, intensity - FALL_PER_TICK);
        }

        if (EyeConfig.HEARTBEAT.get() && intensity > 0.15F && !mc.isPaused()) {
            if (--nextBeat <= 0) {
                float i = Math.min(intensity, 1F);
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.WARDEN_HEARTBEAT,
                        0.85F + 0.25F * i, 0.35F + 0.6F * i));
                nextBeat = Math.round(Mth.lerp(i, 22F, 9F)); // 55 -> 130 bpm
            }
        } else {
            nextBeat = 0;
        }
    }

    private static EyeColor findGazedEye(Minecraft mc, ClientLevel level) {
        Camera cam = mc.gameRenderer.getMainCamera();
        if (!cam.isInitialized()) return null;
        Vec3 from = cam.getPosition();
        Vec3 look = new Vec3(cam.getLookVector());

        EyeColor best = null;
        double bestScore = Double.MAX_VALUE;
        for (EyeBlockEntity eye : new ArrayList<>(EyeBlockEntity.CLIENT_EYES)) {
            if (eye.isRemoved() || eye.getLevel() != level) continue;
            Vec3 centre = Vec3.atCenterOf(eye.getBlockPos());
            Vec3 to = centre.subtract(from);
            double dist = to.length();
            if (dist < 0.75) continue;
            double angle = Math.acos(Mth.clamp(to.dot(look) / dist, -1.0, 1.0));
            double cone = Math.max(Math.atan(EYE_RADIUS / dist), MIN_ANGLE);
            if (angle > cone) continue;
            double score = angle / cone;
            if (score >= bestScore) continue;
            if (EyeConfig.REQUIRE_LINE_OF_SIGHT.get() && !canSee(level, mc, from, centre, dist)) continue;
            best = eye.color();
            bestScore = score;
        }
        return best;
    }

    private static boolean canSee(ClientLevel level, Minecraft mc, Vec3 from, Vec3 centre, double dist) {
        // VISUAL shapes: glass, panes and the eye itself are see-through; solid blocks are not.
        BlockHitResult hit = level.clip(new ClipContext(from, centre, ClipContext.Block.VISUAL,
                ClipContext.Fluid.NONE, mc.player));
        if (hit.getType() == HitResult.Type.MISS) return true;
        // The flames extend past the block; an obstruction right next to the eye still lets you see it.
        return hit.getLocation().distanceTo(from) >= dist - EYE_RADIUS;
    }

    /** Smoothed intensity for this frame (0 = no effect, 1 = full, up to 1.5 when you keep staring). */
    public static float intensity(float partialTick) {
        return Mth.lerp(partialTick, prevIntensity, intensity);
    }

    public static float time(float partialTick) { return (ticks + partialTick) / 20F; }
    public static float r() { return r; }
    public static float g() { return g; }
    public static float b() { return b; }

    public static void reset() {
        intensity = prevIntensity = 0;
        EyeBlockEntity.CLIENT_EYES.clear();
    }

    private GazeTracker() {}
}
