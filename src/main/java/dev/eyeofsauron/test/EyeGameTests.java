package dev.eyeofsauron.test;

import dev.eyeofsauron.EyeColor;
import dev.eyeofsauron.EyeItems;
import dev.eyeofsauron.EyeOfSauron;
import dev.eyeofsauron.EyePlacement;
import dev.eyeofsauron.EyeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.phys.AABB;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Optional;

/** In-world tests. Run with {@code ./gradlew runGameTestServer}. */
@GameTestHolder(EyeOfSauron.MODID)
@PrefixGameTestTemplate(false)
public final class EyeGameTests {
    private static final String EMPTY = "empty";

    @GameTest(template = EMPTY)
    public static void itemRoundTrips(GameTestHelper h) {
        for (EyeColor c : EyeColor.values()) {
            ItemStack s = EyeItems.create(c, 1);
            h.assertTrue(s.is(Items.ENDER_EYE), "eye item for " + c + " is not an ender eye");
            h.assertTrue(EyeItems.colorOf(s).equals(Optional.of(c)), "colour did not round-trip for " + c);
            CustomModelData cmd = s.get(DataComponents.CUSTOM_MODEL_DATA);
            h.assertTrue(cmd != null && cmd.value() == c.ordinal() + 1, "custom_model_data wrong for " + c);
        }
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void plainEnderEyeIsNotAnEye(GameTestHelper h) {
        h.assertTrue(EyeItems.colorOf(new ItemStack(Items.ENDER_EYE)).isEmpty(), "plain ender eye read as an eye");
        h.succeed();
    }

    private static final BlockPos EYE = new BlockPos(4, 2, 4);

    private static List<Entity> eyeEntities(GameTestHelper h, BlockPos abs) {
        return h.getLevel().getEntities((Entity) null, new AABB(abs).inflate(0.25), EyeRegistry::isEyeEntity);
    }

    @GameTest(template = EMPTY)
    public static void placeSpawnsLightDisplayAndInteraction(GameTestHelper h) {
        BlockPos abs = h.absolutePos(EYE);
        h.assertTrue(EyePlacement.place(h.getLevel(), abs, EyeColor.RED), "place returned false");
        h.assertBlockState(EYE, s -> s.is(Blocks.LIGHT) && s.getValue(LightBlock.LEVEL) == 15, () -> "no level-15 light block");
        List<Entity> found = eyeEntities(h, abs);
        h.assertTrue(found.stream().filter(e -> e instanceof Display.ItemDisplay d
                && EyeItems.colorOf(d.getSlot(0).get()).equals(Optional.of(EyeColor.RED))).count() == 1, "expected one red item_display");
        h.assertTrue(found.stream().filter(e -> e instanceof Interaction).count() == 1, "expected one interaction entity");
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void placeRejectsOccupiedSpot(GameTestHelper h) {
        h.setBlock(EYE, Blocks.STONE);
        BlockPos abs = h.absolutePos(EYE);
        h.assertFalse(EyePlacement.place(h.getLevel(), abs, EyeColor.RED), "placed into stone");
        h.assertTrue(eyeEntities(h, abs).isEmpty(), "entities spawned for a rejected placement");
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void removeClearsEverythingAndDrops(GameTestHelper h) {
        BlockPos abs = h.absolutePos(EYE);
        EyePlacement.place(h.getLevel(), abs, EyeColor.BLUE);
        h.assertTrue(EyePlacement.remove(h.getLevel(), abs, true), "remove returned false");
        h.assertTrue(eyeEntities(h, abs).isEmpty(), "eye entities left behind");
        h.assertBlock(EYE, b -> b == Blocks.AIR, "light block left behind");
        List<ItemEntity> drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(1.5));
        h.assertTrue(drops.size() == 1 && EyeItems.colorOf(drops.get(0).getItem()).equals(Optional.of(EyeColor.BLUE)),
                "expected exactly one blue eye item dropped");
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void creativeBreakDropsNothing(GameTestHelper h) {
        BlockPos abs = h.absolutePos(EYE);
        EyePlacement.place(h.getLevel(), abs, EyeColor.RED);
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.CREATIVE);
        Entity interaction = eyeEntities(h, abs).stream().filter(e -> e instanceof Interaction).findFirst().orElseThrow();
        player.attack(interaction);
        h.assertTrue(eyeEntities(h, abs).isEmpty(), "eye not removed by a creative punch");
        h.assertTrue(h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(1.5)).isEmpty(), "creative break dropped an item");
        h.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 60)
    public static void orphanEntitiesRemovedWhenLightGone(GameTestHelper h) {
        BlockPos abs = h.absolutePos(EYE);
        EyePlacement.place(h.getLevel(), abs, EyeColor.RED);
        h.setBlock(EYE, Blocks.AIR);
        h.succeedWhen(() -> h.assertTrue(eyeEntities(h, abs).isEmpty(), "orphan eye entities still present"));
    }

    @GameTest(template = EMPTY)
    public static void registryDropsUnloadedEyes(GameTestHelper h) {
        BlockPos abs = h.absolutePos(EYE);
        EyePlacement.place(h.getLevel(), abs, EyeColor.RED);
        h.assertTrue(EyeRegistry.eyes(h.getLevel()).stream().anyMatch(e -> e.pos().equals(abs)), "placed eye not in registry");
        eyeEntities(h, abs).forEach(Entity::discard);
        h.assertTrue(EyeRegistry.eyes(h.getLevel()).stream().noneMatch(e -> e.pos().equals(abs)), "registry kept a removed eye");
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void giveCommandGivesTaggedEyes(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        var server = h.getLevel().getServer();
        var source = server.createCommandSourceStack().withSuppressedOutput();
        var dispatcher = server.getCommands().getDispatcher();
        try {
            dispatcher.execute("eye give " + player.getGameProfile().getName() + " blue 3", source);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException ex) {
            throw new net.minecraft.gametest.framework.GameTestAssertException("give failed: " + ex.getMessage());
        }
        int blue = 0;
        for (ItemStack s : player.getInventory().items) {
            if (EyeItems.colorOf(s).equals(Optional.of(EyeColor.BLUE))) blue += s.getCount();
        }
        h.assertTrue(blue == 3, "expected 3 blue eyes, got " + blue);
        boolean rejected = false;
        try {
            dispatcher.execute("eye give " + player.getGameProfile().getName() + " chartreuse", source);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException ex) {
            rejected = true;
        }
        h.assertTrue(rejected, "unknown colour was accepted");
        h.succeed();
    }

    private EyeGameTests() {}
}
