package dev.eyeofsauron;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Client-side options for the gaze effect (config/eyeofsauron-client.toml). */
public final class EyeConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.DoubleValue OVERLAY_STRENGTH;
    public static final ModConfigSpec.BooleanValue CAMERA_SHAKE;
    public static final ModConfigSpec.BooleanValue FOV_SQUEEZE;
    public static final ModConfigSpec.BooleanValue HEARTBEAT;
    public static final ModConfigSpec.BooleanValue REQUIRE_LINE_OF_SIGHT;
    public static final ModConfigSpec.DoubleValue EYE_BRIGHTNESS;
    public static final ModConfigSpec.DoubleValue GLOW_BRIGHTNESS;
    public static final ModConfigSpec.DoubleValue BLOOM_STRENGTH;
    public static final ModConfigSpec.BooleanValue COLORED_LIGHT;
    public static final ModConfigSpec.IntValue LIGHT_RADIUS;
    public static final ModConfigSpec.DoubleValue LIGHT_STRENGTH;
    public static final ModConfigSpec.BooleanValue GOD_RAYS;
    public static final ModConfigSpec.DoubleValue RAY_STRENGTH;
    public static final ModConfigSpec.BooleanValue HEAT_HAZE;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("gaze");
        OVERLAY_STRENGTH = b.comment("Strength of the screen overlay when you meet the Eye's gaze (0 disables it).")
                .defineInRange("overlayStrength", 1.0, 0.0, 1.5);
        CAMERA_SHAKE = b.comment("Subtle camera tremble while staring at the Eye.")
                .define("cameraShake", true);
        FOV_SQUEEZE = b.comment("Narrow the field of view (tunnel vision) while staring at the Eye.")
                .define("fovSqueeze", true);
        HEARTBEAT = b.comment("Play a heartbeat that quickens while staring at the Eye.")
                .define("heartbeat", true);
        REQUIRE_LINE_OF_SIGHT = b.comment("If true, walls block the gaze. Glass and other see-through blocks never do.")
                .define("requireLineOfSight", true);
        b.pop();
        b.push("lighting");
        EYE_BRIGHTNESS = b.comment("Exposure of the Eye's fire (HDR). Higher = hotter and whiter, texture is kept by tone mapping.")
                .defineInRange("eyeBrightness", 1.0, 0.25, 4.0);
        GLOW_BRIGHTNESS = b.comment("Brightness of the light-scattering halo around the Eye.")
                .defineInRange("glowBrightness", 1.0, 0.0, 4.0);
        BLOOM_STRENGTH = b.comment("Strength of the HDR bloom (the glow made from the Eye's own light).")
                .defineInRange("bloomStrength", 0.3, 0.0, 1.5);
        COLORED_LIGHT = b.comment("Light nearby blocks in the Eye's own colour (screen-space shader effect).")
                .define("coloredLight", true);
        LIGHT_RADIUS = b.comment("How far the coloured light reaches, in blocks.")
                .defineInRange("lightRadius", 22, 4, 64);
        LIGHT_STRENGTH = b.comment("Brightness of the coloured light.")
                .defineInRange("lightStrength", 1.0, 0.0, 3.0);
        GOD_RAYS = b.comment("Shader-style light rays streaming from the Eye, blocked by anything in front of it.")
                .define("godRays", true);
        RAY_STRENGTH = b.comment("Brightness of the light rays.")
                .defineInRange("rayStrength", 1.5, 0.0, 4.0);
        HEAT_HAZE = b.comment("Heat shimmer distorting the air around the Eye.")
                .define("heatHaze", true);
        b.pop();
        SPEC = b.build();
    }

    private EyeConfig() {}
}
