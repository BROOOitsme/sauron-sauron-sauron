package dev.eyeofsauron;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/**
 * Every eye currently loaded in a level, on either logical side. An eye is identified by its
 * {@code item_display}, whose item carries the eye colour (see {@link EyeItems}); this works on the
 * client too, where entity tags are not synced. Fed by {@link EyeEvents} from entity join/leave.
 */
public final class EyeRegistry {
    public static final String TAG = "eyeofsauron.eye";

    public record Eye(BlockPos pos, EyeColor color, Display.ItemDisplay display) {}

    private static final Map<Level, Map<BlockPos, Eye>> EYES = Collections.synchronizedMap(new WeakHashMap<>());

    public static Collection<Eye> eyes(Level level) {
        synchronized (EYES) {
            Map<BlockPos, Eye> m = EYES.get(level);
            if (m == null) return List.of();
            List<Eye> out = new ArrayList<>(m.size());
            for (Eye eye : m.values()) if (!eye.display().isRemoved()) out.add(eye);
            return out;
        }
    }

    /** The eye's item_display (identified by its item) or its tagged interaction entity. */
    public static boolean isEyeEntity(Entity e) {
        if (e instanceof Display.ItemDisplay d) return EyeItems.colorOf(d.getSlot(0).get()).isPresent();
        return e instanceof Interaction && e.getTags().contains(TAG);
    }

    /** Registers the entity if it is an eye display. Returns whether it was. */
    public static boolean track(Entity e) {
        if (!(e instanceof Display.ItemDisplay d)) return false;
        Optional<EyeColor> color = EyeItems.colorOf(d.getSlot(0).get());
        if (color.isEmpty()) return false;
        BlockPos pos = BlockPos.containing(d.position());
        synchronized (EYES) {
            EYES.computeIfAbsent(d.level(), l -> new LinkedHashMap<>()).put(pos, new Eye(pos, color.get(), d));
        }
        return true;
    }

    public static void untrack(Entity e) {
        if (!(e instanceof Display.ItemDisplay)) return;
        synchronized (EYES) {
            Map<BlockPos, Eye> m = EYES.get(e.level());
            if (m != null) m.values().removeIf(eye -> eye.display() == e);
        }
    }

    /**
     * Re-registers every eye display loaded in the level and drops removed ones. Join/leave events
     * are not always paired (a chunk that flickers hidden-visible fires leave but no join), so the
     * server calls this from its periodic sweep.
     */
    static void resync(ServerLevel level) {
        for (Display.ItemDisplay d : level.getEntities(EntityTypeTest.forClass(Display.ItemDisplay.class), e -> !e.isRemoved())) {
            track(d);
        }
        synchronized (EYES) {
            Map<BlockPos, Eye> m = EYES.get(level);
            if (m != null) m.values().removeIf(eye -> eye.display().isRemoved());
        }
    }

    static void clear(Level level) {
        EYES.remove(level);
    }

    private EyeRegistry() {}
}
