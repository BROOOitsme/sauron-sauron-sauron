package dev.eyeofsauron;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;

import java.util.Optional;

/**
 * The eye item is a vanilla ender eye carrying {@code custom_data {eyeofsauron:{color:"red"}}}, so
 * the mod registers no items and players without it can still join. {@code custom_model_data}
 * picks the eye's model in the resource pack.
 */
public final class EyeItems {
    static final String KEY = "eyeofsauron";

    public static ItemStack create(EyeColor color, int count) {
        ItemStack stack = new ItemStack(Items.ENDER_EYE, count);
        CompoundTag data = new CompoundTag();
        data.putString("color", color.getSerializedName());
        CompoundTag root = new CompoundTag();
        root.put(KEY, data);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(root));
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(color.customModelData()));
        stack.set(DataComponents.ITEM_NAME, Component.translatableWithFallback(
                "item.eyeofsauron.eye." + color.getSerializedName(), color.prettyName() + " Eye of Sauron"));
        stack.set(DataComponents.RARITY, Rarity.EPIC);
        return stack;
    }

    public static Optional<EyeColor> colorOf(ItemStack stack) {
        if (stack.isEmpty() || !stack.is(Items.ENDER_EYE)) return Optional.empty();
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return Optional.empty();
        CompoundTag root = data.copyTag();
        if (!root.contains(KEY, Tag.TAG_COMPOUND)) return Optional.empty();
        return EyeColor.byName(root.getCompound(KEY).getString("color"));
    }

    private EyeItems() {}
}
