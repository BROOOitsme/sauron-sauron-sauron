package dev.eyeofsauron.client;

import dev.eyeofsauron.EyeRegistry;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;

import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Client side of the hybrid: finds the server's eye {@code item_display} entities, registers them
 * as eyes for the HDR renderer and hides their vanilla sprite (by clearing the item locally).
 *
 * <p>An entity joins the client level before its synced data (the item) arrives, so new item
 * displays are kept pending and re-checked every tick until their item shows up.
 */
final class ClientEyeHider {
    /** How long to wait for a display's item before deciding it is not an eye. */
    private static final int MAX_WAIT_TICKS = 100;
    private static final Map<Display.ItemDisplay, Integer> PENDING = new WeakHashMap<>();

    static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof Display.ItemDisplay d) {
            PENDING.put(d, 0);
        }
    }

    static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide()) PENDING.remove(event.getEntity());
    }

    static void tick() {
        Iterator<Map.Entry<Display.ItemDisplay, Integer>> it = PENDING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Display.ItemDisplay, Integer> e = it.next();
            Display.ItemDisplay d = e.getKey();
            if (d.isRemoved()) {
                it.remove();
            } else if (EyeRegistry.track(d)) {
                d.getSlot(0).set(ItemStack.EMPTY); // hide the vanilla sprite; the HDR eye replaces it
                it.remove();
            } else if (e.getValue() >= MAX_WAIT_TICKS) {
                it.remove();
            } else {
                e.setValue(e.getValue() + 1);
            }
        }
    }

    static void clear() {
        PENDING.clear();
    }

    private ClientEyeHider() {}
}
