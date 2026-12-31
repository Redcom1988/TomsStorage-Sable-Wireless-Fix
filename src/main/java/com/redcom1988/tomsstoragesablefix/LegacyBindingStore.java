package com.redcom1988.tomsstoragesablefix;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

public final class LegacyBindingStore extends SavedData {

    public record Entry(ResourceKey<Level> fromDim, BlockPos fromPos, ResourceKey<Level> toDim, BlockPos toPos) {
    }

    private static final String DATA_NAME = "tomsstoragesablefix_legacy_bindings";

    private static final SavedData.Factory<LegacyBindingStore> FACTORY =
            new SavedData.Factory<>(LegacyBindingStore::new, LegacyBindingStore::load);

    private final Map<String, Entry> entries = new HashMap<>();

    public static LegacyBindingStore get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    public void record(ResourceKey<Level> fromDim, BlockPos fromPos, ResourceKey<Level> toDim, BlockPos toPos) {
        entries.put(key(fromDim, fromPos), new Entry(fromDim, fromPos.immutable(), toDim, toPos.immutable()));
        setDirty();
    }

    public Entry resolve(ResourceKey<Level> dim, BlockPos pos) {
        return entries.get(key(dim, pos));
    }

    private static String key(ResourceKey<Level> dim, BlockPos pos) {
        return dim.location() + "|" + pos.getX() + "," + pos.getY() + "," + pos.getZ();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        final ListTag list = new ListTag();
        for (final Entry entry : entries.values()) {
            final CompoundTag c = new CompoundTag();
            c.putString("from_dim", entry.fromDim().location().toString());
            c.putIntArray("from_pos", new int[] { entry.fromPos().getX(), entry.fromPos().getY(), entry.fromPos().getZ() });
            c.putString("to_dim", entry.toDim().location().toString());
            c.putIntArray("to_pos", new int[] { entry.toPos().getX(), entry.toPos().getY(), entry.toPos().getZ() });
            list.add(c);
        }
        tag.put("entries", list);
        return tag;
    }

    private static LegacyBindingStore load(CompoundTag tag, HolderLookup.Provider registries) {
        final LegacyBindingStore store = new LegacyBindingStore();
        final ListTag list = tag.getList("entries", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            final CompoundTag c = list.getCompound(i);
            try {
                final ResourceKey<Level> fromDim = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(c.getString("from_dim")));
                final ResourceKey<Level> toDim = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(c.getString("to_dim")));
                final int[] from = c.getIntArray("from_pos");
                final int[] to = c.getIntArray("to_pos");
                if (from.length == 3 && to.length == 3) {
                    final Entry entry = new Entry(fromDim, new BlockPos(from[0], from[1], from[2]), toDim, new BlockPos(to[0], to[1], to[2]));
                    store.entries.put(key(fromDim, entry.fromPos()), entry);
                }
            } catch (final RuntimeException ignored) {
            }
        }
        return store;
    }
}
