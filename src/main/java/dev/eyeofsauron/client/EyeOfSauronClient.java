package dev.eyeofsauron.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.eyeofsauron.EyeConfig;
import dev.eyeofsauron.EyeColor;
import dev.eyeofsauron.EyeItems;
import dev.eyeofsauron.EyeOfSauron;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Matrix4f;

@Mod(value = EyeOfSauron.MODID, dist = Dist.CLIENT)
public class EyeOfSauronClient {
    public EyeOfSauronClient(IEventBus modBus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);

        modBus.addListener(RegisterShadersEvent.class, e -> {
            try {
                EyeShaders.register(e);
            } catch (java.io.IOException ex) {
                throw new RuntimeException("Eye of Sauron: failed to load shaders", ex);
            }
        });
        modBus.addListener(RegisterGuiLayersEvent.class, e -> e.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS,
                ResourceLocation.fromNamespaceAndPath(EyeOfSauron.MODID, "gaze"), EyeOfSauronClient::renderOverlay));

        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, EyeWorldRenderer::onRenderStage);
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, ClientEyeHider::onJoin);
        NeoForge.EVENT_BUS.addListener(EntityLeaveLevelEvent.class, ClientEyeHider::onLeave);
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            ClientEyeHider.tick();
            GazeTracker.tick();
        });
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                for (EyeColor c : EyeColor.values()) e.accept(EyeItems.create(c, 1));
            }
        });
        NeoForge.EVENT_BUS.addListener(LevelEvent.Unload.class, e -> {
            if (e.getLevel().isClientSide()) {
                GazeTracker.reset();
                ClientEyeHider.clear();
            }
        });
        NeoForge.EVENT_BUS.addListener(ViewportEvent.ComputeFov.class, EyeOfSauronClient::onFov);
        NeoForge.EVENT_BUS.addListener(ViewportEvent.ComputeCameraAngles.class, EyeOfSauronClient::onCameraAngles);
    }

    private static void onFov(ViewportEvent.ComputeFov e) {
        if (!EyeConfig.FOV_SQUEEZE.get()) return;
        float i = Math.min(GazeTracker.intensity((float) e.getPartialTick()), 1.5F);
        if (i <= 0) return;
        // Tunnel vision: the world narrows toward the Eye (up to ~15% zoom).
        e.setFOV(e.getFOV() * (1.0 - 0.1 * i));
    }

    private static void onCameraAngles(ViewportEvent.ComputeCameraAngles e) {
        if (!EyeConfig.CAMERA_SHAKE.get()) return;
        float pt = (float) e.getPartialTick();
        float i = Math.min(GazeTracker.intensity(pt), 1.5F);
        if (i <= 0) return;
        float t = GazeTracker.time(pt);
        // Low, uneasy tremble - a fraction of a degree, never enough to move your aim.
        float amp = 0.35F * i * i;
        e.setRoll(e.getRoll() + amp * (Mth.sin(t * 7.3F) * 0.6F + Mth.sin(t * 13.1F) * 0.4F));
        e.setPitch(e.getPitch() + amp * 0.4F * Mth.sin(t * 9.7F + 1.3F));
        e.setYaw(e.getYaw() + amp * 0.4F * Mth.sin(t * 8.1F + 0.4F));
    }

    private static void renderOverlay(GuiGraphics gg, DeltaTracker delta) {
        ShaderInstance shader = EyeShaders.overlay;
        float strength = EyeConfig.OVERLAY_STRENGTH.get().floatValue();
        float pt = delta.getGameTimeDeltaPartialTick(false);
        float i = GazeTracker.intensity(pt) * strength;
        if (shader == null || i <= 0.001F) return;

        gg.flush();
        int w = gg.guiWidth(), h = gg.guiHeight();
        shader.safeGetUniform("Intensity").set(i);
        shader.safeGetUniform("Time").set(GazeTracker.time(pt));
        shader.safeGetUniform("Aspect").set((float) w / Math.max(h, 1));
        shader.safeGetUniform("EyeColor").set(GazeTracker.r(), GazeTracker.g(), GazeTracker.b());

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        RenderSystem.setShader(() -> shader);

        Matrix4f m = gg.pose().last().pose();
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buf.addVertex(m, 0, h, 0).setUv(0, 1);
        buf.addVertex(m, w, h, 0).setUv(1, 1);
        buf.addVertex(m, w, 0, 0).setUv(1, 0);
        buf.addVertex(m, 0, 0, 0).setUv(0, 0);
        BufferUploader.drawWithShader(buf.buildOrThrow());

        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }
}
