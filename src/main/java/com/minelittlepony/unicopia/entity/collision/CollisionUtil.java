package com.minelittlepony.unicopia.entity.collision;

import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public interface CollisionUtil {
    static boolean boxIntersectsSphere(Vec3d center, double radius, Box box) {
        radius += MathHelper.EPSILON;
        final Vec3d boxOrigin = box.getCenter();

        // The cheapest of all checks
        if (boxOrigin.isInRange(center, radius + shortestSide(box) * 0.5)) {
            return true;
        }

        // If it's not in this range it's definitely not colliding
        if (!boxOrigin.isInRange(center, radius + longestSide(box) * 0.5)) {
            return false;
        }

        // Find a point on the sphere in the direction of the box
        return box.contains(getIntersectionPoint(boxOrigin, center, radius));
    }

    static double longestSide(Box box) {
        return Math.max(Math.max(box.getLengthX(), box.getLengthZ()), box.getLengthY());
    }

    static double shortestSide(Box box) {
        return Math.max(Math.max(box.getLengthX(), box.getLengthZ()), box.getLengthY());
    }

    static Vec3d getIntersectionPoint(Vec3d a, Vec3d b, double radius) {
        return a
                .subtract(b)
                .normalize()
                .multiply(radius)
                .add(b);
    }
}
