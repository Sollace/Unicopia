package com.minelittlepony.unicopia.server.world;

import java.util.Locale;
import java.util.stream.StreamSupport;

import org.jetbrains.annotations.Nullable;

import com.minelittlepony.unicopia.USounds;
import com.minelittlepony.unicopia.Unicopia;
import com.minelittlepony.unicopia.network.Channel;
import com.minelittlepony.unicopia.network.MsgZapAppleStage;
import com.minelittlepony.unicopia.particle.LightningBoltParticleEffect;
import com.minelittlepony.unicopia.particle.ParticleUtils;
import com.minelittlepony.unicopia.util.MeteorlogicalUtil;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.minelittlepony.unicopia.util.MeteorlogicalUtil.DayPhase;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.MoonPhase;
import net.minecraft.world.PersistentState;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.dimension.DimensionType;
import net.minecraft.world.event.GameEvent;

public class ZapAppleStageStore extends PersistentState {
    private static final Identifier ID = Unicopia.id("zap_apple_stage");
    static final long MOON_PHASES = DimensionType.MOON_SIZES.length;
    private static final PersistentStateKey<ZapAppleStageStore> KEY = new PersistentStateKey<>(ID, RecordCodecBuilder.create(o -> o.group(
            Stage.CODEC.fieldOf("stage").forGetter(i -> i.lastStage),
            DayPhase.CODEC.optionalFieldOf("phase", null).forGetter(i -> i.lastPhase),
            Codec.BOOL.fieldOf("playedMoonEffect").forGetter(i -> i.playedMoonEffect),
            Codec.INT.fieldOf("nextLightningEvent").forGetter(i -> i.nextLightningEvent)
    ).apply(o, ZapAppleStageStore::new)), ZapAppleStageStore::new);

    public static ZapAppleStageStore get(WorldView world) {
        return KEY.get(world);
    }

    private Stage lastStage = Stage.HIBERNATING;
    @Nullable
    private DayPhase lastPhase;

    private boolean playedMoonEffect;
    private int nextLightningEvent = 1200;

    private ZapAppleStageStore() { }

    private ZapAppleStageStore(Stage lastStage, @Nullable DayPhase lastPhase, boolean playedMoonEffect, int nextLightningEvent) {
        this.lastStage = lastStage;
        this.lastPhase = lastPhase;
        this.playedMoonEffect = playedMoonEffect;
        this.nextLightningEvent = nextLightningEvent;
    }

    public void tick(World world) {
        DayPhase phase = MeteorlogicalUtil.getDayPhase(world);

        if (phase != lastPhase) {
            // only trigger on the day-to-night transition
            if (!phase.isDay() && (lastPhase == null || phase.isDay() != lastPhase.isDay())
                    // cycle starts on a full moon
                    && (lastStage != Stage.HIBERNATING || getMoonPhase(world) == MoonPhase.FULL_MOON)) {
                progressStage(world);
            }

            lastPhase = phase;
            markDirty();
        }


        if (!lastPhase.isDay() && nextLightningEvent > 0) {
            nextLightningEvent--;
            markDirty();
        }
    }

    private void progressStage(World world) {
        lastStage = lastStage.getNext();
        playedMoonEffect = false;
        Channel.SERVER_ZAP_STAGE.sendToAllPlayers(new MsgZapAppleStage(lastStage), world);
    }

    public void playMoonEffect(World world, BlockPos pos) {
        if (!playedMoonEffect) {
            playedMoonEffect = true;
            markDirty();

            world.playSound(null, pos.getX(), pos.getY(), pos.getZ(), USounds.AMBIENT_ZAP_APPLE_RIPEN, SoundCategory.BLOCKS, 1.5F, 0.3F, world.random.nextInt(1200));
        }
    }

    public void triggerLightningStrike(World world, BlockPos pos) {
        world.emitGameEvent(GameEvent.LIGHTNING_STRIKE, pos, GameEvent.Emitter.of(world.getBlockState(pos)));
        ParticleUtils.spawnParticle(world, LightningBoltParticleEffect.DEFAULT, Vec3d.ofCenter(pos), Vec3d.ZERO);

        if (nextLightningEvent <= 0) {
            StreamSupport.stream(BlockPos.iterateRandomly(world.random, 20, pos, 10).spliterator(), false)
                .filter(p -> world.isAir(p) && !world.isAir(p.down()) && world.isSkyVisible(p))
                .findFirst().ifPresent(p -> {
                    LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(world, SpawnReason.EVENT);
                    bolt.refreshPositionAfterTeleport(Vec3d.ofBottomCenter(pos));
                    bolt.setCosmetic(true);
                    world.spawnEntity(bolt);
                    nextLightningEvent = world.getRandom().nextBetween(1200, 8000);
                    markDirty();
                });
        }
    }

    /**
     * Returns the current zap apple ripening stage.
     */
    public Stage getStage() {
        return lastStage;
    }

    static MoonPhase getMoonPhase(World world) {
        return world.getEnvironmentAttributes().getAttributeValue(EnvironmentAttributes.MOON_PHASE_VISUAL);
    }

    public enum Stage implements StringIdentifiable {
        HIBERNATING,
        GREENING,
        FLOWERING,
        FRUITING,
        RIPE;

        static final Stage[] VALUES = values();
        static final float MAX = VALUES.length;

        public static final Codec<Stage> CODEC = StringIdentifiable.createCodec(Stage::values);
        public static final PacketCodec<ByteBuf, Stage> PACKET_CODEC = PacketCodecs.indexed(i -> VALUES[i], Stage::ordinal);

        private final float ordinal = ordinal();

        public Stage getNext() {
            return byId((ordinal() + 1) % VALUES.length);
        }

        public Stage getPrevious() {
            return byId(((ordinal() - 1) + VALUES.length) % VALUES.length);
        }

        public float getStageProgress(@Nullable World world) {
            if (world == null) {
                return 0;
            }
            float skyAngle = MeteorlogicalUtil.getSkyAngle(world);
            float dayProgress = ((skyAngle + 1.5F) % 3F) / 3F;
            if (this == HIBERNATING) {
                return (getMoonPhase(world).ordinal() + dayProgress) / MOON_PHASES;
            }

            return dayProgress;
        }

        public float getCycleProgress(@Nullable World world) {
            return MathHelper.lerp(getStageProgress(world), ordinal, ordinal + 1) / MAX;
        }

        private static Stage byId(int id) {
            return VALUES[MathHelper.clamp(id, 0, VALUES.length)];
        }

        @Override
        public String asString() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
