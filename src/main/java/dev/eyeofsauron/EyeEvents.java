package dev.eyeofsauron;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.Optional;

/** Game-bus listeners shared by both sides: registry upkeep, placing and breaking eyes. */
public final class EyeEvents {
    private static final int ORPHAN_CHECK_INTERVAL = 20;

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, e -> EyeRegistry.track(e.getEntity()));
        NeoForge.EVENT_BUS.addListener(EntityLeaveLevelEvent.class, e -> EyeRegistry.untrack(e.getEntity()));
        NeoForge.EVENT_BUS.addListener(LevelEvent.Unload.class, e -> {
            if (e.getLevel() instanceof net.minecraft.world.level.Level l) EyeRegistry.clear(l);
        });
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickBlock.class, EyeEvents::onUseOnBlock);
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickItem.class, EyeEvents::onUseItem);
        NeoForge.EVENT_BUS.addListener(AttackEntityEvent.class, EyeEvents::onAttack);
        NeoForge.EVENT_BUS.addListener(LevelTickEvent.Post.class, EyeEvents::onLevelTick);
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> EyeCommand.register(e.getDispatcher()));
        NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Post.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p && p.tickCount % 2 == 0) ServerGaze.tickPlayer(p);
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) ServerGaze.offerPack(p);
        });
    }

    private static void onUseOnBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        ItemStack stack = event.getItemStack();
        Optional<EyeColor> color = EyeItems.colorOf(stack);
        if (color.isEmpty()) return;
        BlockPos clicked = event.getPos();
        BlockState clickedState = level.getBlockState(clicked);
        BlockPos target = clickedState.canBeReplaced() && !clickedState.is(Blocks.LIGHT)
                ? clicked : clicked.relative(event.getFace() == null ? net.minecraft.core.Direction.UP : event.getFace());
        Player player = event.getEntity();
        if (player.mayUseItemAt(target, event.getFace(), stack) && EyePlacement.place(level, target, color.get())) {
            if (!player.getAbilities().instabuild) stack.shrink(1);
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getLevel().isClientSide() || EyeItems.colorOf(event.getItemStack()).isEmpty()) return;
        event.setCanceled(true); // never throw an eye item like an ender eye
        event.setCancellationResult(InteractionResult.FAIL);
    }

    private static void onAttack(AttackEntityEvent event) {
        if (!(event.getTarget().level() instanceof ServerLevel level) || !EyeRegistry.isEyeEntity(event.getTarget())) return;
        BlockPos pos = BlockPos.containing(event.getTarget().position());
        EyePlacement.remove(level, pos, !event.getEntity().getAbilities().instabuild);
        event.setCanceled(true);
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % ORPHAN_CHECK_INTERVAL != 0) return;
        for (EyeRegistry.Eye eye : EyeRegistry.eyes(level)) {
            if (level.isLoaded(eye.pos()) && !level.getBlockState(eye.pos()).is(Blocks.LIGHT)) {
                EyePlacement.remove(level, eye.pos(), false);
            }
        }
    }

    private EyeEvents() {}
}
