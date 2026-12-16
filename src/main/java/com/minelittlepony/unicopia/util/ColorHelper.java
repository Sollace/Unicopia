package com.minelittlepony.unicopia.util;

import net.minecraft.entity.Entity;
import net.minecraft.util.DyeColor;
import net.minecraft.util.math.MathHelper;

import static net.minecraft.util.math.ColorHelper.*;

import net.minecraft.client.util.ColorLerper;

public interface ColorHelper {
    static int getRainbowColor(Entity entity, int colorDuration, float tickDelta) {
        int age = MathHelper.floor(entity.age + tickDelta);
        int index = age / colorDuration + entity.getId();
        int maxIndex = DyeColor.values().length;
        int prevIndex = index % maxIndex;
        int nextIndex = (index + 1) % maxIndex;
        float delta = (entity.age % colorDuration + tickDelta) / colorDuration;
        int from = ColorLerper.Type.SHEEP.getArgb(DyeColor.byIndex(prevIndex));
        int to = ColorLerper.Type.SHEEP.getArgb(DyeColor.byIndex(nextIndex));
        return lerp(delta, from, to);
    }

    static float[] changeSaturation(float red, float green, float blue, float intensity) {
        float avg = (red + green + blue) / 3F;
        float r = avg + (red - avg) * intensity;
        float g = avg + (green - avg) * intensity;
        float b = avg + (blue - avg) * intensity;

        if (r > 1) {
            g -= r - 1;
            b -= r - 1;
            r = 1;
        }
        if (g > 1) {
            r -= g - 1;
            b -= g - 1;
            g = 1;
        }
        if (b > 1) {
            r -= b - 1;
            g -= b - 1;
            b = 1;
        }

        return new float[] {r, g, b};
    }

    static int saturate(int color, float intensity) {
        float a = getAlpha(color) / 255F,
                red = getRed(color) / 255F,
                green = getGreen(color) / 255F,
                blue = getBlue(color) / 255F;
        float avg = (red + green + blue) / 3F;
        float r = avg + (red - avg) * intensity,
                g = avg + (green - avg) * intensity,
                b = avg + (blue - avg) * intensity;

        if (r > 1) {
            g -= r - 1;
            b -= r - 1;
            r = 1;
        }
        if (g > 1) {
            r -= g - 1;
            b -= g - 1;
            g = 1;
        }
        if (b > 1) {
            r -= b - 1;
            g -= b - 1;
            b = 1;
        }

        return fromFloats(a, r, g, b);
    }
}
