package dev.eyeofsauron.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import dev.eyeofsauron.EyeOfSauron;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

import java.io.IOException;

public final class EyeShaders {
    public static ShaderInstance body;
    public static ShaderInstance glow;
    public static ShaderInstance raySource;
    public static ShaderInstance haze;
    public static ShaderInstance lightComposite;
    public static ShaderInstance bloomDown;
    public static ShaderInstance bloomUp;
    public static ShaderInstance hdrComposite;
    public static ShaderInstance overlay;

    static void register(RegisterShadersEvent event) throws IOException {
        var rp = event.getResourceProvider();
        event.registerShader(new ShaderInstance(rp, id("eye_body"), DefaultVertexFormat.POSITION_TEX_COLOR), s -> body = s);
        event.registerShader(new ShaderInstance(rp, id("eye_glow"), DefaultVertexFormat.POSITION_TEX_COLOR), s -> glow = s);
        event.registerShader(new ShaderInstance(rp, id("eye_haze"), DefaultVertexFormat.POSITION_TEX_COLOR), s -> haze = s);
        event.registerShader(new ShaderInstance(rp, id("eye_ray_source"), DefaultVertexFormat.POSITION_TEX_COLOR), s -> raySource = s);
        event.registerShader(new ShaderInstance(rp, id("eye_light_composite"), DefaultVertexFormat.POSITION), s -> lightComposite = s);
        event.registerShader(new ShaderInstance(rp, id("eye_bloom_down"), DefaultVertexFormat.POSITION), s -> bloomDown = s);
        event.registerShader(new ShaderInstance(rp, id("eye_bloom_up"), DefaultVertexFormat.POSITION), s -> bloomUp = s);
        event.registerShader(new ShaderInstance(rp, id("eye_hdr_composite"), DefaultVertexFormat.POSITION), s -> hdrComposite = s);
        event.registerShader(new ShaderInstance(rp, id("gaze_overlay"), DefaultVertexFormat.POSITION_TEX), s -> overlay = s);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(EyeOfSauron.MODID, path);
    }

    private EyeShaders() {}
}
