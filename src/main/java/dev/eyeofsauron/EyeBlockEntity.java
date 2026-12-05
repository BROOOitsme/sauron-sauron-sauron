package dev.eyeofsauron;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Stateless block entity. It exists so the eye can be drawn by a renderer, and so the client can
 * keep a list of every loaded eye for the gaze check. Nothing is saved and nothing ticks.
 */
public class EyeBlockEntity extends BlockEntity {
    /** Eyes loaded in the client world. Common-side collection so no client classes leak to servers. */
    public static final Set<EyeBlockEntity> CLIENT_EYES = Collections.newSetFromMap(new WeakHashMap<>());

    public EyeBlockEntity(BlockPos pos, BlockState state) {
        super(EyeOfSauron.EYE_BE.get(), pos, state);
    }

    public EyeColor color() {
        return getBlockState().getBlock() instanceof EyeBlock eye ? eye.color() : EyeColor.RED;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && level.isClientSide) CLIENT_EYES.add(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        CLIENT_EYES.remove(this);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        CLIENT_EYES.remove(this);
    }
}
