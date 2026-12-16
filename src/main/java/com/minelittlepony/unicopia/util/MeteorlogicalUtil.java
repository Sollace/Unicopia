package com.minelittlepony.unicopia.util;

import java.util.Locale;

import com.minelittlepony.unicopia.client.UnicopiaClient;
import com.minelittlepony.unicopia.server.world.UnicopiaWorldProperties;
import com.minelittlepony.unicopia.util.serialization.PacketCodecUtils;
import com.mojang.serialization.Codec;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.Entity;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.LightType;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import net.minecraft.world.attribute.EnvironmentAttributes;

public interface MeteorlogicalUtil {
    long DAY_LENGTH = 24000L;
    float DEGREES_PER_DAY = 360F;
    float TICKS_PER_DEGREE = DAY_LENGTH / DEGREES_PER_DAY;
    float SUNRISE_ANGLE = 0.78451777F * DEGREES_PER_DAY;

    float SUNRISE = 0;
    float NOON = 0.5F;
    float SUNSET = 1;
    float MIDNIGHT = 1.5F;
    float MOONSET = 2;

    static long wrapDaytime(long time) {
        time %= DAY_LENGTH;
        while (time < 0) {
            time += DAY_LENGTH;
        }
        return time;
    }

    static float entityRotationToSunAngle(float pitch, float yaw) {
        return pitchToSunAngle(pitch, wrapPositiveDegrees(yaw) >= 180);
    }

    static float pitchToSunAngle(float pitch, boolean isFacingEast) {
        float sunAngle = pitchToSkyAngle(pitch, isFacingEast);
        return wrapPositiveDegrees(((sunAngle / 2F) - 0.25F) * DEGREES_PER_DAY);
    }

    static float entityRotationToSkyAngle(float pitch, float yaw) {
        // sun side: yaw is [180...360] when skyAngle <= 0.5 || skyAngle >= 1.5
        return pitchToSkyAngle(pitch, wrapPositiveDegrees(yaw) >= 180);
    }

    static float pitchToSkyAngle(float pitch, boolean isFacingEast) {
        pitch = (-pitch / 180F);
        if (!isFacingEast) {
            pitch = 1F - pitch;
        }
        if (pitch < 0) {
            pitch += 2;
        }
        return pitch;
    }

    static float wrapPositiveDegrees(float angle) {
        while (angle < 0) {
            angle += 360;
        }

        angle %= 360;
        return angle;
    }

    static long sunAngleToDayTime(float sunAngle) {
        float ticks = (sunAngle - SUNRISE_ANGLE) * TICKS_PER_DEGREE;
        while (ticks < 0) {
            ticks += DAY_LENGTH;
        }

        return MathHelper.lfloor(ticks % DAY_LENGTH);
    }

    static boolean isBetween(float skyAngle, float start, float end) {
        return skyAngle >= start && skyAngle <= end;
    }

    static boolean isCloseTo(float skyAngle, float value, float deviation) {
        return isBetween(skyAngle, value - deviation, value + deviation);
    }

    static boolean isLookingIntoSun(World world, Entity entity) {

        // check first whether the world has a sun
        if (!world.getDimension().hasSkyLight()) {
            return false;
        }

        // check if sun is obscured by clouds
        if (world.hasRain(entity.getBlockPos()) || world.isThundering()) {
            return false;
        }

        // check if day,
        // and player is looking towards the sun, and that there isn't a block obstructing their view
        return isFacingIntoSun(world, entity)
                && entity.raycast(100, 1, true).getType() == Type.MISS;
    }

    static boolean isFacingIntoSun(World world, Entity entity) {
        return getSkyAngle(entity.getEntityWorld()) < SUNSET
            && intersectsCelestialBody(world, entity.getPitch(1), entity.getHeadYaw(), false);
    }

    static boolean intersectsCelestialBody(World world, float pitch, float yaw, boolean moon) {
        yaw = wrapPositiveDegrees(yaw + getTangentialSkyAngle(world));
        pitch = entityRotationToSkyAngle(pitch, yaw);

        final float skyAngle = getSkyAngle(world);
        final boolean isTargetEast = skyAngle <= 0.5F || skyAngle >= 1.5F;

        final float expectedYaw = (moon ? !isTargetEast : isTargetEast) ? 270 : 90;
        final boolean matchYaw = isCloseTo(yaw, expectedYaw, moon ? 3F : 5F) || isCloseTo(pitch, 0.5F, 0.03F) || isCloseTo(pitch, 1.5F, 0.03F);
        final boolean matchPitch = (isCloseTo(pitch, (moon ? skyAngle + 1 : skyAngle), moon ? 0.15F : 0.03F) || (moon && isCloseTo(pitch + 1, skyAngle, 0.15F)));
        return matchYaw && matchPitch;
    }

    static float getTangentialSkyAngle(World world) {
        if (world.isClient()) {
            return UnicopiaClient.getInstance().tangentalSkyAngle.getValue();
        }
        return UnicopiaWorldProperties.forWorld((ServerWorld)world).getTangentalSkyAngle();
    }

    static float getSunIntensity(World world) {
        float skyAngle = getSkyAngle(world);
        if (skyAngle > SUNSET) {
            return 0;
        }

        // intensity (0-1) has a peak at 0.5 (midday)
        float intensity = MathHelper.cos((skyAngle - 0.5F) * MathHelper.PI);

        if (world.isRaining()) {
            intensity *= 0.5;
        }
        if (world.isThundering()) {
            intensity *= 0.5;
        }

        return intensity;
    }

    /**
     * Gets the sun angle on a scale of 0-2 where 0=sunrise, 1=sunset, and >1 is night
     *
     * 0 = sunrise
     * 0-0.5 = morning
     * 0.5 = noon
     * 0.5-1 = evening
     * 1 = sunset
     * 1-1.5 = night
     * 1.5 = midnight
     * 1.5-0 = night
     *
     * @param world
     * @return The sun angle
     */
    static float getSkyAngle(WorldView world) {
        return ((getRawSunAngle(world) + 0.25F) % 1F) * 2;
    }

    static float getRawSunAngle(WorldView world) {
        return world.getEnvironmentAttributes().getAttributeValue(EnvironmentAttributes.SUN_ANGLE_VISUAL);
    }

    /**
     * Gets the current day phase.
     */
    static DayPhase getDayPhase(WorldView world) {
        float skyAngle = getSkyAngle(world);

        if (isCloseTo(skyAngle, SUNRISE, 0.1F)) {
            return DayPhase.SUNRISE;
        }
        if (skyAngle < 0.5F) {
            return DayPhase.MORNING;
        }
        if (isCloseTo(skyAngle, NOON, 0.1F)) {
            return DayPhase.NOON;
        }
        if (skyAngle < 1F) {
            return DayPhase.EVENING;
        }
        if (isCloseTo(skyAngle, SUNSET, 0.1F)) {
            return DayPhase.SUNSET;
        }
        if (skyAngle < MIDNIGHT) {
            return DayPhase.NIGHT;
        }
        if (isCloseTo(skyAngle, MIDNIGHT, 0.1F)) {
            return DayPhase.MIDNIGHT;
        }
        return DayPhase.AFTER_MIDNIGHT;
    }

    static boolean isPositionExposedToSun(World world, BlockPos pos) {
        if (world.isClient()) {
            world.calculateAmbientDarkness();
        }

        return world.getDimension().hasSkyLight()
                && world.getLightLevel(LightType.SKY, pos) >= 12
                && !world.isRaining()
                && !world.isThundering()
                && world.isDay();
    }

    public record CelestialCollissionResult(HitType type, boolean east, boolean targetEast) {
        public static final PacketCodec<ByteBuf, CelestialCollissionResult> PACKET_CODEC = PacketCodec.tuple(
                HitType.PACKET_CODECS, CelestialCollissionResult::type,
                PacketCodecs.BOOLEAN, CelestialCollissionResult::east,
                PacketCodecs.BOOLEAN, CelestialCollissionResult::targetEast,
                CelestialCollissionResult::new
        );


        public static CelestialCollissionResult of(World world, float pitch, float yaw) {
            HitType type = HitType.NONE;

            if (intersectsCelestialBody(world, -pitch, yaw, false)) {
                type = HitType.SUN;
            } else if (intersectsCelestialBody(world, -pitch, yaw, true)) {
                type = HitType.MOON;
            }

            boolean isFacingEast = wrapPositiveDegrees(yaw + getTangentialSkyAngle(world)) >= 180;
            final float skyAngle = getSkyAngle(world);
            final boolean isTargetEast = skyAngle <= 0.5F || skyAngle >= 1.5F;
            return new CelestialCollissionResult(type, isFacingEast, isTargetEast);
        }

        public enum HitType {
            SUN,
            MOON,
            NONE;

            public static final PacketCodec<ByteBuf, HitType> PACKET_CODECS = PacketCodecUtils.ofEnum(HitType.class);
        }

    }

    public enum DayPhase implements StringIdentifiable {
        SUNRISE(true),
        MORNING(true),
        NOON(true),
        EVENING(true),
        SUNSET(false),
        NIGHT(false),
        MIDNIGHT(false),
        AFTER_MIDNIGHT(false);

        public static final DayPhase[] VALUES = values();

        public static final Codec<DayPhase> CODEC = StringIdentifiable.createCodec(DayPhase::values);
        public static final PacketCodec<ByteBuf, DayPhase> PACKET_CODEC = PacketCodecs.indexed(i -> VALUES[i], DayPhase::ordinal);

        private final boolean day;
        private final boolean transitionary;

        private final String name = name().toLowerCase(Locale.ROOT);

        DayPhase(boolean day) {
            this.day = day;
            this.transitionary = ordinal() % 2 == 0;
        }

        public boolean isDay() {
            return day;
        }

        public boolean isTransition() {
            return transitionary;
        }

        public DayPhase simplified() {
            if (this == SUNRISE) {
                return MORNING;
            }
            if (this == NOON || this == SUNSET) {
                return EVENING;
            }
            if (this == MIDNIGHT || this == AFTER_MIDNIGHT) {
                return NIGHT;
            }
            return this;
        }

        @Override
        public String asString() {
            return name;
        }
    }
}
