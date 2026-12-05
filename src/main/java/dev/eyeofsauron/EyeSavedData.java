package dev.eyeofsauron;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Positions of every eye placed in a level, saved with the world. Lets the cleanup sweep find an
 * eye whose entities were killed (e.g. {@code /kill}) and remove its now-invisible light block.
 */
final class EyeSavedData extends SavedData {
    private static final String NAME = "eyeofsauron_eyes";
    private final Set<BlockPos> positions = new LinkedHashSet<>();

    static EyeSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(EyeSavedData::new, EyeSavedData::load, null), NAME);
    }

    private static EyeSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        EyeSavedData data = new EyeSavedData();
        for (long l : tag.getLongArray("positions")) data.positions.add(BlockPos.of(l));
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("positions", new LongArrayTag(positions.stream().mapToLong(BlockPos::asLong).toArray()));
        return tag;
    }

    void add(BlockPos pos) { if (positions.add(pos.immutable())) setDirty(); }
    void remove(BlockPos pos) { if (positions.remove(pos)) setDirty(); }
    Set<BlockPos> positions() { return Set.copyOf(positions); }
}
