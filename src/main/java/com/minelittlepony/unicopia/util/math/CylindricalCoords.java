package com.minelittlepony.unicopia.util.math;

import net.minecraft.util.math.MathHelper;

public final class CylindricalCoords {
    public static float getX(double radius, double angle) {
        return (float)(radius * MathHelper.sin((float)angle));
    }

    public static float getY(double radius, double angle) {
        return (float)(radius * MathHelper.cos((float)angle));
    }
}
