package dev.eyeofsauron;

import com.mojang.serialization.Codec;
import java.util.Arrays;
import java.util.Optional;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.material.MapColor;

/**
 * Colour variants of the Eye. {@code fire} is the main flame colour fed to the shaders;
 * the shaders derive the dark rim and the white-hot core from it.
 */
public enum EyeColor implements StringRepresentable {
    RED("red", 0xFF4A0C, MapColor.COLOR_RED),
    ORANGE("orange", 0xFF8A14, MapColor.COLOR_ORANGE),
    YELLOW("yellow", 0xFFD21E, MapColor.COLOR_YELLOW),
    LIME("lime", 0x8CFF1E, MapColor.COLOR_LIGHT_GREEN),
    GREEN("green", 0x1ED24A, MapColor.COLOR_GREEN),
    CYAN("cyan", 0x14E0D8, MapColor.COLOR_CYAN),
    LIGHT_BLUE("light_blue", 0x46B4FF, MapColor.COLOR_LIGHT_BLUE),
    BLUE("blue", 0x2856FF, MapColor.COLOR_BLUE),
    PURPLE("purple", 0x9A32FF, MapColor.COLOR_PURPLE),
    MAGENTA("magenta", 0xFF32E0, MapColor.COLOR_MAGENTA),
    PINK("pink", 0xFF6EB4, MapColor.COLOR_PINK),
    WHITE("white", 0xD8E6FF, MapColor.SNOW),
    LIGHT_GRAY("light_gray", 0xB4B8C8, MapColor.COLOR_LIGHT_GRAY),
    GRAY("gray", 0x78808F, MapColor.COLOR_GRAY),
    BROWN("brown", 0xB0601C, MapColor.COLOR_BROWN),
    BLACK("black", 0x5A1EB4, MapColor.COLOR_BLACK); // "shadow flame": deep violet so it still glows

    public static final Codec<EyeColor> CODEC = StringRepresentable.fromEnum(EyeColor::values);

    private final String name;
    private final int fire;
    private final MapColor mapColor;

    EyeColor(String name, int fire, MapColor mapColor) {
        this.name = name;
        this.fire = fire;
        this.mapColor = mapColor;
    }

    public int fire() { return fire; }
    public float r() { return ((fire >> 16) & 0xFF) / 255f; }
    public float g() { return ((fire >> 8) & 0xFF) / 255f; }
    public float b() { return (fire & 0xFF) / 255f; }
    public MapColor mapColor() { return mapColor; }

    /** Value of the item's custom_model_data (1..16), used by the resource pack. */
    public int customModelData() { return ordinal() + 1; }

    /** "light_blue" -> "Light Blue". */
    public String prettyName() {
        StringBuilder b = new StringBuilder();
        for (String part : name.split("_")) {
            if (!b.isEmpty()) b.append(' ');
            b.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return b.toString();
    }

    public static Optional<EyeColor> byName(String name) {
        return Arrays.stream(values()).filter(c -> c.name.equals(name)).findFirst();
    }

    @Override
    public String getSerializedName() { return name; }
}
