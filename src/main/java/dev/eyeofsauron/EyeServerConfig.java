package dev.eyeofsauron;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Server-side options (config/eyeofsauron-common.toml). COMMON, not SERVER, on purpose: SERVER
 * configs are synced to clients, which players without the mod don't have.
 */
public final class EyeServerConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.ConfigValue<String> RESOURCE_PACK_URL;
    public static final ModConfigSpec.ConfigValue<String> RESOURCE_PACK_SHA1;
    public static final ModConfigSpec.BooleanValue VANILLA_GAZE_DARKNESS;
    public static final ModConfigSpec.BooleanValue VANILLA_GAZE_HEARTBEAT;

    /** Where the eye resource pack for players without the mod lives; SHA-1 of build/resourcepack/sauron-resourcepack.zip. Regenerate with ./gradlew resourcePackZip when textures change. */
    static final String DEFAULT_PACK_URL =
            "https://github.com/BROOOitsme/sauron-sauron-sauron/releases/download/v2.0.0/sauron-resourcepack.zip";
    static final String DEFAULT_PACK_SHA1 = "1428c30ae05253af0f9d6d8e4194540c4f9d80b2";

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("players_without_the_mod");
        RESOURCE_PACK_URL = b.comment("Resource pack offered on join to players without the mod (gives the eye its texture). Empty = don't offer.")
                .define("resourcePackUrl", DEFAULT_PACK_URL);
        RESOURCE_PACK_SHA1 = b.comment("SHA-1 of that pack (40 hex chars), so clients can cache it. Empty = no check.")
                .define("resourcePackSha1", DEFAULT_PACK_SHA1);
        VANILLA_GAZE_DARKNESS = b.comment("Give the vanilla Darkness effect while they stare at an eye.")
                .define("gazeDarkness", true);
        VANILLA_GAZE_HEARTBEAT = b.comment("Play a heartbeat to them while they stare at an eye.")
                .define("gazeHeartbeat", true);
        b.pop();
        SPEC = b.build();
    }

    private EyeServerConfig() {}
}
