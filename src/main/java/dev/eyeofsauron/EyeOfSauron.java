package dev.eyeofsauron;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.Map;

@Mod(EyeOfSauron.MODID)
public class EyeOfSauron {
    public static final String MODID = "eyeofsauron";

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final Map<EyeColor, DeferredBlock<EyeBlock>> EYES = new EnumMap<>(EyeColor.class);
    public static final Map<EyeColor, DeferredItem<BlockItem>> EYE_ITEMS = new EnumMap<>(EyeColor.class);

    static {
        for (EyeColor color : EyeColor.values()) {
            String id = color.getSerializedName() + "_eye_of_sauron";
            DeferredBlock<EyeBlock> block = BLOCKS.register(id, () -> new EyeBlock(
                    BlockBehaviour.Properties.of()
                            .mapColor(color.mapColor())
                            .strength(1.5F, 1200.0F)
                            .lightLevel(s -> 15)
                            .emissiveRendering((s, l, p) -> true)
                            .noCollission()
                            .noOcclusion()
                            .isViewBlocking((s, l, p) -> false)
                            .isSuffocating((s, l, p) -> false)
                            .isValidSpawn((s, l, p, e) -> false)
                            .pushReaction(PushReaction.BLOCK)
                            .sound(SoundType.AMETHYST),
                    color));
            EYES.put(color, block);
            EYE_ITEMS.put(color, ITEMS.registerSimpleBlockItem(id, block, new Item.Properties().rarity(Rarity.EPIC)));
        }
    }

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EyeBlockEntity>> EYE_BE =
            BLOCK_ENTITIES.register("eye", () -> BlockEntityType.Builder.of(EyeBlockEntity::new,
                    EYES.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("eyes", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.eyeofsauron"))
                    .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
                    .icon(() -> EYE_ITEMS.get(EyeColor.RED).get().getDefaultInstance())
                    .displayItems((params, out) -> EYE_ITEMS.values().forEach(i -> out.accept(i.get())))
                    .build());

    public EyeOfSauron(IEventBus modBus, ModContainer container) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
        container.registerConfig(ModConfig.Type.CLIENT, EyeConfig.SPEC);
    }
}
