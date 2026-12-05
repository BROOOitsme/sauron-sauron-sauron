package dev.eyeofsauron;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.level.Level;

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
            return m == null ? List.of() : new ArrayList<>(m.values());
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

    static void untrack(Entity e) {
        if (!(e instanceof Display.ItemDisplay)) return;
        synchronized (EYES) {
            Map<BlockPos, Eye> m = EYES.get(e.level());
            if (m != null) m.values().removeIf(eye -> eye.display() == e);
        }
    }

    static void clear(Level level) {
        EYES.remove(level);
    }

    private EyeRegistry() {}
}
