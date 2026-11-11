package com.minelittlepony.unicopia.server.world.chunk;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.MathHelper;

public class PositionalDataMap<T extends PositionalDataMap.Hotspot> {
    private final Long2ObjectMap<Chunk<T>> chunks = new Long2ObjectOpenHashMap<>();
    private final Map<T, Set<Chunk<T>>> entryToChunks = new WeakHashMap<>();

    public Set<T> getState(BlockPos pos) {
        Chunk<T> chunk = chunks.get(ChunkPos.toLong(pos));
        return chunk == null ? Set.of() : chunk.getState(pos);
    }

    @Nullable
    public Chunk<T> getChunk(ChunkPos pos) {
        return chunks.get(pos.toLong());
    }

    public void remove(T entry) {
        Set<Chunk<T>> chunks = entryToChunks.remove(entry);
        if (chunks != null) {
            chunks.forEach(chunk -> chunk.remove(entry));
        }
    }

    public void update(T entry) {
        Box entryBox = new Box(entry.getCenter()).expand(MathHelper.ceil(entry.radius()));
        Set<Chunk<T>> oldChunks = entryToChunks.get(entry);
        Set<Chunk<T>> newChunks = new HashSet<>();
        forEachInBox(entryBox, newChunks::add, true);
        if (oldChunks != null) {
            oldChunks.forEach(chunk -> chunk.remove(entry));
        }
        newChunks.forEach(chunk -> chunk.update(entry, entryBox));
        entryToChunks.put(entry, newChunks);
    }

    public void forEachInBox(Box entryBox, Consumer<Chunk<T>> consumer, boolean update) {
        int minX = ChunkSectionPos.getSectionCoord(entryBox.minX);
        int maxX = ChunkSectionPos.getSectionCoord(entryBox.maxX);
        int minZ = ChunkSectionPos.getSectionCoord(entryBox.minZ);
        int maxZ = ChunkSectionPos.getSectionCoord(entryBox.maxZ);

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                long pos = ChunkPos.toLong(x, z);
                @Nullable Chunk<T> chunk = update ? this.chunks.computeIfAbsent(pos, Chunk::new) : chunks.get(pos);
                if (chunk != null) {
                    consumer.accept(chunk);
                }
            }
        }
    }

    public interface Hotspot {
        float radius();

        BlockPos getCenter();
    }
}
