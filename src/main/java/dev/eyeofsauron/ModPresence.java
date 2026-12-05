package dev.eyeofsauron;

import com.google.common.annotations.VisibleForTesting;
import dev.eyeofsauron.net.HelloPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/** Whether a connected player has this mod installed (and so gets the full client rendering). */
public final class ModPresence {
    private static final Set<ServerPlayer> FORCED = Collections.newSetFromMap(new WeakHashMap<>());

    public static boolean has(ServerPlayer player) {
        if (FORCED.contains(player)) return true;
        try {
            return NetworkRegistry.hasChannel(player.connection, HelloPayload.TYPE.id());
        } catch (RuntimeException e) {
            return false; // no negotiated network setup (e.g. fake players)
        }
    }

    /** GameTests only: mock players have no real connection to negotiate a channel on. */
    @VisibleForTesting
    public static void forceForTests(ServerPlayer player) {
        FORCED.add(player);
    }

    private ModPresence() {}
}
