package com.minelittlepony.unicopia.server.world.chunk;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkSectionPos;

public class Chunk<T extends PositionalDataMap.Hotspot> {
    private final Long2ObjectMap<Section<T>> sections = new Long2ObjectOpenHashMap<>();
    private final Map<T, Set<Section<T>>> entryToSections = new WeakHashMap<>();

    Chunk(long pos) { }

    public synchronized Set<T> getState(BlockPos pos) {
        Section<T> section = sections.get(ChunkSectionPos.getSectionCoord(pos.getY()));
        return section == null ? Set.of() : section.getState(pos);
    }

    public synchronized Set<T> getStates() {
        return new HashSet<>(entryToSections.keySet());
    }

    public synchronized boolean remove(T entry) {
        Set<Section<T>> sections = entryToSections.remove(entry);
        if (sections != null) {
            sections.forEach(section -> {
                if (section.remove(entry) && section.isEmpty()) {
                    this.sections.remove(section.pos);
                }
            });
            return true;
        }
        return false;
    }

    public synchronized boolean update(T entry, Box entryBox) {
        Set<Section<T>> oldSections = entryToSections.get(entry);
        Set<Section<T>> newSections = new HashSet<>();
        forEachInBox(entryBox, newSections::add, true);
        if (oldSections != null) {
            oldSections.forEach(section -> {
                if (!newSections.contains(section) && section.remove(entry) && section.isEmpty()) {
                    this.sections.remove(section.pos);
                }
            });
        }
        newSections.forEach(chunk -> chunk.update(entry, entryBox));
        entryToSections.put(entry, newSections);
        return true;
    }

    public void forEachInBox(Box entryBox, Consumer<Section<T>> consumer, boolean update) {
        int minY = ChunkSectionPos.getSectionCoord(entryBox.minY);
        int maxY = ChunkSectionPos.getSectionCoord(entryBox.maxY);
        for (int y = minY; y <= maxY; y++) {
            Section<T> section = update ? this.sections.computeIfAbsent(y, Section::new) : this.sections.get(y);
            if (section != null) {
                consumer.accept(section);
            }
        }
    }
}
