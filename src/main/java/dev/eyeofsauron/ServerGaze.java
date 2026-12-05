package dev.eyeofsauron;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ClientboundResourcePackPushPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * The gaze effect for players WITHOUT the mod, built from vanilla parts: the Darkness effect
 * (a pulsing dark vignette, purely visual) and a heartbeat sent only to them. Players with the mod
 * get the full client-side effect instead, so they are skipped. Also offers them the resource pack.
 */
public final class ServerGaze {
    private static final int DARKNESS_TICKS = 60;
    private static final int DARKNESS_REFRESH_BELOW = 20;
    private static final int HEARTBEAT_INTERVAL = 16;
    private static final UUID PACK_ID = UUID.nameUUIDFromBytes("eyeofsauron-pack".getBytes(StandardCharsets.UTF_8));
    private static final Map<ServerPlayer, Integer> NEXT_BEAT = new WeakHashMap<>();

    /** One gaze check for one player (called every 2 ticks from the player tick event). */
    public static void tickPlayer(ServerPlayer player) {
        if (player.isSpectator() || ModPresence.has(player)) return;
        if (!isGazing(player)) {
            NEXT_BEAT.remove(player);
            return;
        }
        if (EyeServerConfig.VANILLA_GAZE_DARKNESS.get()) {
            MobEffectInstance current = player.getEffect(MobEffects.DARKNESS);
            if (current == null || current.getDuration() < DARKNESS_REFRESH_BELOW) {
                player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, DARKNESS_TICKS, 0, true, false, false));
            }
        }
        if (EyeServerConfig.VANILLA_GAZE_HEARTBEAT.get()) {
            int left = NEXT_BEAT.getOrDefault(player, 0) - 2;
            if (left <= 0) {
                player.connection.send(new ClientboundSoundPacket(
                        BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.WARDEN_HEARTBEAT), SoundSource.AMBIENT,
                        player.getX(), player.getEyeY(), player.getZ(), 0.9F, 1.0F, player.getRandom().nextLong()));
                left = HEARTBEAT_INTERVAL;
            }
            NEXT_BEAT.put(player, left);
        }
    }

    static boolean isGazing(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 from = player.getEyePosition();
        Vec3 look = player.getViewVector(1F);
        for (EyeRegistry.Eye eye : EyeRegistry.eyes(level)) {
            Vec3 c = Vec3.atCenterOf(eye.pos());
            if (GazeMath.score(from.x, from.y, from.z, look.x, look.y, look.z, c.x, c.y, c.z) > 1.0) continue;
            BlockHitResult hit = level.clip(new ClipContext(from, c, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
            if (hit.getType() == HitResult.Type.MISS
                    || hit.getLocation().distanceTo(from) >= c.distanceTo(from) - GazeMath.EYE_RADIUS) {
                return true;
            }
        }
        return false;
    }

    /** Offer the eye resource pack to a player without the mod. */
    static void offerPack(ServerPlayer player) {
        String url = EyeServerConfig.RESOURCE_PACK_URL.get().trim();
        if (url.isEmpty() || ModPresence.has(player)) return;
        player.connection.send(new ClientboundResourcePackPushPacket(PACK_ID, url,
                EyeServerConfig.RESOURCE_PACK_SHA1.get().trim(), false,
                Optional.of(Component.literal("Textures for the Eye of Sauron. Without them the eyes look like ender eyes."))));
    }

    private ServerGaze() {}
}
