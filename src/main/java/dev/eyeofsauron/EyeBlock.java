package dev.eyeofsauron;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The Eye. Purely visual: no collision, no ticking, no interaction. The 3x3 flaming eye is
 * drawn by {@link dev.eyeofsauron.client.EyeRenderer}; the block itself only has a 1x1
 * selection box so it can be targeted and broken.
 */
public class EyeBlock extends BaseEntityBlock {
    public static final MapCodec<EyeBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            EyeColor.CODEC.fieldOf("color").forGetter(EyeBlock::color),
            propertiesCodec()
    ).apply(i, (c, p) -> new EyeBlock(p, c)));

    private final EyeColor color;

    public EyeBlock(Properties properties, EyeColor color) {
        super(properties);
        this.color = color;
    }

    public EyeColor color() { return color; }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        // No baked model: everything is drawn by the block entity renderer.
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return Shapes.empty();
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return Shapes.empty();
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EyeBlockEntity(pos, state);
    }
}
