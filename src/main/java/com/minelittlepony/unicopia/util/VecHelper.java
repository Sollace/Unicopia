package com.minelittlepony.unicopia.util;

import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.EntityView;

public interface VecHelper {

    static Vec3d lerp(float delta, Vec3d a, Vec3d b) {
        return new Vec3d(
                MathHelper.lerp(delta, a.x, b.x),
                MathHelper.lerp(delta, a.y, b.y),
                MathHelper.lerp(delta, a.z, b.z)
        );
    }

    static Vec3d divide(Vec3d one, Vec3d two) {
        return new Vec3d(one.x / two.x, one.y / two.y, one.z / two.z);
    }

    static Vec3d gaussian(Random random) {
        return supply(() -> random.nextGaussian());
    }

    static Vec3d triangular(Random random, double mode, double deviation) {
        return supply(() -> random.nextTriangular(mode, deviation));
    }

    static Vec3d supply(DoubleSupplier rng) {
        return new Vec3d(rng.getAsDouble(), rng.getAsDouble(), rng.getAsDouble());
    }

    static Supplier<Vec3d> supplier(DoubleSupplier rng) {
        return () -> supply(rng);
    }

    static Supplier<Vec3d> sphere(Random rng) {
        return sphere(rng, 1);
    }

    static Supplier<Vec3d> sphere(Random rng, double radius) {
        return supplier(() -> (rng.nextGaussian() - 0.5) * radius);
    }

    static Predicate<Entity> inRange(Vec3d center, double range) {
        return e -> {
            double dist = MathHelper.square(range + e.getWidth() * 0.5);
            return e.squaredDistanceTo(center) <= dist
                || e.squaredDistanceTo(center.getX(), center.getY() - e.getStandingEyeHeight(), center.getZ()) <= dist;
        };
    }

    static List<Entity> findInRange(@Nullable Entity origin, EntityView w, Vec3d pos, double radius, @Nullable Predicate<Entity> predicate) {
        return w.getOtherEntities(origin, rangeBox(pos, radius + 1.5), predicate == null ? inRange(pos, radius) : inRange(pos, radius).and(predicate));
    }

    static List<Entity> findInRange(@Nullable Entity origin, EntityView w, Vec3d pos, double radius) {
        return w.getOtherEntities(origin, rangeBox(pos, radius + 1.5), inRange(pos, radius));
    }

    static Box rangeBox(Vec3d center, double radius) {
        double diameter = radius * 2;
        return Box.of(center, diameter, diameter, diameter);
    }
}
