package dev.eyeofsauron;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.Optional;

/**
 * An eye in the world is three vanilla things at one block position: an invisible level-15
 * {@code light} block, a camera-facing full-bright {@code item_display} showing the eye item, and
 * an {@code interaction} entity so it can be punched.
 */
public final class EyePlacement {
    static final float DISPLAY_SCALE = 3.75F;

    private static final String DISPLAY_SNBT = "{id:\"minecraft:item_display\",billboard:\"center\","
            + "brightness:{sky:15,block:15},view_range:4.0f,Tags:[\"" + EyeRegistry.TAG + "\"],"
            + "transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],"
            + "translation:[0f,0f,0f],scale:[" + DISPLAY_SCALE + "f," + DISPLAY_SCALE + "f," + DISPLAY_SCALE + "f]}}";
    private static final String INTERACTION_SNBT = "{id:\"minecraft:interaction\",width:1.0f,height:1.0f,"
            + "response:1b,Tags:[\"" + EyeRegistry.TAG + "\"]}";

    /** Places an eye at {@code pos}. Fails (and changes nothing) if the spot is taken. */
    public static boolean place(ServerLevel level, BlockPos pos, EyeColor color) {
        BlockState existing = level.getBlockState(pos);
        if (!existing.isAir() && !(existing.canBeReplaced() && !existing.is(Blocks.LIGHT))) return false;
        if (!eyeEntitiesAt(level, pos).isEmpty()) return false;
        try {
            CompoundTag display = TagParser.parseTag(DISPLAY_SNBT);
            display.put("item", EyeItems.create(color, 1).save(level.registryAccess()));
            Entity d = EntityType.loadEntityRecursive(display, level, e -> {
                e.moveTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 0F, 0F);
                return e;
            });
            Entity i = EntityType.loadEntityRecursive(TagParser.parseTag(INTERACTION_SNBT), level, e -> {
                e.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0F, 0F);
                return e;
            });
            if (d == null || i == null || !level.addFreshEntity(d)) return false;
            if (!level.addFreshEntity(i)
                    || !level.setBlock(pos, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15), Block.UPDATE_ALL)) {
                d.discard();
                i.discard();
                return false;
            }
            EyeSavedData.get(level).add(pos);
            return true;
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException ex) {
            throw new IllegalStateException("Bad eye entity SNBT", ex);
        }
    }

    /** Removes the eye at {@code pos}; drops its item if asked. Returns whether anything was removed. */
    public static boolean remove(ServerLevel level, BlockPos pos, boolean dropItem) {
        List<Entity> entities = eyeEntitiesAt(level, pos);
        Optional<EyeColor> color = entities.stream()
                .filter(e -> e instanceof Display.ItemDisplay)
                .map(e -> EyeItems.colorOf(((Display.ItemDisplay) e).getSlot(0).get()))
                .flatMap(Optional::stream).findFirst();
        entities.forEach(Entity::discard);
        boolean hadLight = level.getBlockState(pos).is(Blocks.LIGHT);
        if (hadLight) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        if (dropItem && color.isPresent()) Block.popResource(level, pos, EyeItems.create(color.get(), 1));
        EyeSavedData.get(level).remove(pos);
        return !entities.isEmpty() || hadLight;
    }

    static List<Entity> eyeEntitiesAt(ServerLevel level, BlockPos pos) {
        return level.getEntities((Entity) null, new AABB(pos).inflate(0.25),
                e -> EyeRegistry.isEyeEntity(e) && BlockPos.containing(e.position()).equals(pos));
    }

    private EyePlacement() {}
}
