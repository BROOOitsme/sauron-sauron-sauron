package dev.eyeofsauron;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

/**
 * The mod adds no registry entries (blocks, items, entities...), so players without it can join a
 * server that has it. Eyes are vanilla entities driven by the server; see the design doc in
 * docs/superpowers/specs.
 */
@Mod(EyeOfSauron.MODID)
public class EyeOfSauron {
    public static final String MODID = "eyeofsauron";

    public EyeOfSauron(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, EyeConfig.SPEC);
        EyeEvents.register();
    }
}
