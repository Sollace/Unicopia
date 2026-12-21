package com.minelittlepony.unicopia.server.world;

import java.util.List;
import java.util.Map;
import java.util.function.*;

import org.jetbrains.annotations.Nullable;

import com.minelittlepony.unicopia.util.Tickable;
import com.minelittlepony.unicopia.util.Untyped;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.PersistentState;
import net.minecraft.world.World;

/**
 * An overlay which stores per-block data for a world.
 */
public class WorldOverlay<T extends WorldOverlay.State> extends PersistentState implements Tickable {

    private final Long2ObjectMap<Chunk> chunks = new Long2ObjectOpenHashMap<>();

    private final Object locker = new Object();

    private final Supplier<T> factory;
    @Nullable
    private final BiConsumer<Long2ObjectMap<T>, List<ServerPlayerEntity>> updateSender;

    public static <T extends WorldOverlay.State> Supplier<WorldOverlay<T>> createFactory(Supplier<T> stateFactory, @Nullable BiConsumer<Long2ObjectMap<T>, List<ServerPlayerEntity>> updateSender) {
        return () -> new WorldOverlay<>(stateFactory, updateSender);
    }

    public static <T extends WorldOverlay.State> Codec<WorldOverlay<T>> codec(Codec<T> stateCodec, Supplier<WorldOverlay<T>> factory) {
        return Codec.unboundedMap(Codec.LONG, ChunkStates.codec(stateCodec)).fieldOf("chunks").xmap(chunks -> {
            var overlay = factory.get();
            overlay.setChunks(chunks);
            return overlay;
        }, overlay -> Untyped.cast(overlay.chunks)).codec();
    }

    public static <T extends State> PersistentStateKey<WorldOverlay<T>> createAccessor(Identifier id, Codec<T> stateCodec, Supplier<WorldOverlay<T>> factory) {
        return new PersistentStateKey<>(id, codec(stateCodec, factory), factory);
    }

    private WorldOverlay(Supplier<T> factory, @Nullable BiConsumer<Long2ObjectMap<T>, List<ServerPlayerEntity>> updateSender) {
        this.factory = factory;
        this.updateSender = updateSender;
    }

    private void setChunks(Map<Long, ChunkLike<T>> chunks) {
        chunks.entrySet().forEach(chunk -> {
            this.chunks.put(chunk.getKey().longValue(), new Chunk(chunk.getKey(), chunk.getValue()));
        });
    }

    @Nullable
    public T getState(BlockPos pos) {
        return getChunk(pos).getState(pos);
    }

    public T getOrCreateState(BlockPos pos) {
        synchronized (locker) {
            return getChunk(pos).getOrCreateState(pos);
        }
    }

    private Chunk getChunk(BlockPos pos) {
        return chunks.computeIfAbsent(ChunkPos.toLong(pos), Chunk::new);
    }

    public void setState(BlockPos pos, @Nullable T state) {
        synchronized (locker) {
            getChunk(pos).setState(pos, state);
            markDirty();
        }
    }

    @Override
    public void tick(World world) {
        synchronized (locker) {
            chunks.long2ObjectEntrySet().removeIf(entry -> entry.getValue().tick());

            if (updateSender != null && world instanceof ServerWorld sw) {
                chunks.forEach((chunkPos, chunk) -> chunk.sendUpdates(sw));
            }
        }
    }

    interface ChunkLike<T> {
        Map<Long, T> states();
    }

    private record ChunkStates<T extends WorldOverlay.State>(Map<Long, T> states) implements ChunkLike<T> {
        public static <T extends WorldOverlay.State> Codec<? extends ChunkLike<T>> codec(Codec<T> stateCodec) {
            return RecordCodecBuilder.create(i -> i.group(
                    Codec.unboundedMap(Codec.LONG, stateCodec).fieldOf("states").forGetter(ChunkLike::states)
            ).apply(i, ChunkStates::new));
        }
    }

    private final class Chunk implements ChunkLike<T> {
        private final Long2ObjectMap<T> states;

        private final long pos;

        Chunk(long pos) {
            this.pos = pos;
            this.states = new Long2ObjectOpenHashMap<>();
        }

        Chunk(long pos, ChunkLike<T> states) {
            this.pos = pos;
            this.states = new Long2ObjectOpenHashMap<>(states.states());
        }

        @Override
        public Map<Long, T> states() {
            return states;
        }

        @Nullable
        public T getState(BlockPos pos) {
            return states.get(pos.asLong());
        }

        public T getOrCreateState(BlockPos pos) {
            return states.computeIfAbsent(pos.asLong(), l -> factory.get());
        }

        public void setState(BlockPos pos, @Nullable T state) {
            if (state == null) {
                states.remove(pos.asLong());
            } else {
                states.put(pos.asLong(), state);
            }
        }

        boolean tick() {
            states.long2ObjectEntrySet().removeIf(e -> e.getValue().tick());
            return states.isEmpty();
        }

        void sendUpdates(ServerWorld world) {
            if (!world.getChunkManager().isChunkLoaded(ChunkPos.getPackedX(pos), ChunkPos.getPackedZ(pos))) {
                return;
            }

            List<ServerPlayerEntity> players = world.getChunkManager().chunkLoadingManager.getPlayersWatchingChunk(new ChunkPos(pos), false);

            if (!players.isEmpty()) {
                updateSender.accept(states, players);
            }
        }
    }

    public interface State {
        boolean tick();
    }
}
