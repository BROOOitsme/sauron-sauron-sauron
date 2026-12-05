package dev.eyeofsauron.test;

import dev.eyeofsauron.EyeColor;
import dev.eyeofsauron.EyeItems;
import dev.eyeofsauron.EyeOfSauron;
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

    private EyeGameTests() {}
}
