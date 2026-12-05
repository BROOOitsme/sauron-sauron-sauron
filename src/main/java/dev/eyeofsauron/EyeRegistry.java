package dev.eyeofsauron;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.Level;

import java.util.Collection;
import java.util.List;

/** Every eye currently loaded in a level (either logical side). Fed by entity join/leave events. */
public final class EyeRegistry {
    public record Eye(BlockPos pos, EyeColor color, Display.ItemDisplay display) {}

    public static Collection<Eye> eyes(Level level) {
        return List.of();
    }

    private EyeRegistry() {}
}
