package com.minelittlepony.unicopia.client.gui;

import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.*;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.math.MathHelper;

import com.minelittlepony.unicopia.util.math.CylindricalCoords;
import com.mojang.blaze3d.pipeline.RenderPipeline;

public final class GradientUtil {
    public static void fillVerticalGradient(DrawContext context, int startX, int startY, int stopY, int endX, int endY, int colorStart, int colorStop, int colorEnd) {
        context.state.addSimpleElement(new VerticalGradient(RenderPipelines.GUI_TEXTURED, TextureSetup.empty(), new Matrix3x2f(context.getMatrices()),
                startX, startY, stopY, endX, endY, colorStart, colorStop, colorEnd,
                context.scissorStack.peekLast()
        ));
    }


    public static void fillRadialGradient(DrawContext context, int startX, int startY, int endX, int endY, int colorStart, int colorEnd, float radius) {
        context.state.addSimpleElement(new RadialGradient(RenderPipelines.GUI_TEXTURED, TextureSetup.empty(), new Matrix3x2f(context.getMatrices()),
                startX, startY, endX, endY, colorStart, colorEnd, radius,
                context.scissorStack.peekLast()
        ));
    }

    private record RadialGradient(
        RenderPipeline pipeline,
        TextureSetup textureSetup,
        Matrix3x2fc matrix,
        int startX, int startY, int endX, int endY, int colorStart, int colorEnd, float radius,
        @Nullable ScreenRect scissorArea,
        @Nullable ScreenRect bounds
    ) implements SimpleGuiElementRenderState {
        private static final double INCREMENT = DrawableUtil.TAU / 30D;
        public RadialGradient(RenderPipeline pipeline, TextureSetup textureSetup, Matrix3x2fc matrix,
                int startX, int startY, int endX, int endY, int colorStart, int colorEnd, float radius,
                @Nullable ScreenRect scissorArea) {
            this(pipeline, textureSetup, matrix, startX, startY, endX, endY, colorStart, colorEnd, radius, scissorArea, createBounds(startX, startY, endX, endY, matrix, scissorArea));
        }

        @Override
        public void setupVertices(VertexConsumer vertices) {
            final float width = endX - startX;
            final float height = endY - startY;

            final float outerRadius = MathHelper.sqrt((width * width) + (height * height)) / 2F;

            final float innerRadius = outerRadius * (1 - radius);

            for (double angle = 0; angle < DrawableUtil.TAU; angle += INCREMENT) {
                clampedVertex(vertices, innerRadius, angle + INCREMENT, startX, endX, startY, endY).color(colorEnd);
                clampedVertex(vertices, innerRadius, angle, startX, endX, startY, endY).color(colorEnd);
                clampedVertex(vertices, outerRadius, angle, startX, endX, startY, endY).color(colorStart);
                clampedVertex(vertices, outerRadius, angle + INCREMENT, startX, endX, startY, endY).color(colorStart);
            }
        }

        private VertexConsumer clampedVertex(VertexConsumer vertices, double radius, double angle, int minX, int maxX, int minY, int maxY) {
            float midX = (maxX - minX) / 2F;
            float midY = (maxY - minY) / 2F;

            float x = midX + CylindricalCoords.getX(radius, angle);
            float y = midY + CylindricalCoords.getY(radius, angle);

            float xPad = (maxX - minX) / 10F;
            float yPad = (maxY - minY) / 20F;

            if (x < minX + xPad) {
                x = minX;
            }
            if (x > maxX - xPad) {
                x = maxX;
            }

            if (y < minY + yPad) {
                y = minY;
            }
            if (y > maxY - yPad) {
                y = maxY;
            }

            return vertices.vertex(matrix, x, y);
        }
    }

    private record VerticalGradient(
        RenderPipeline pipeline,
        TextureSetup textureSetup,
        Matrix3x2fc matrix,
        int startX, int startY, int stopY, int endX, int endY, int colorStart, int colorStop, int colorEnd,
        @Nullable ScreenRect scissorArea,
        @Nullable ScreenRect bounds
    ) implements SimpleGuiElementRenderState {
        public VerticalGradient(RenderPipeline pipeline, TextureSetup textureSetup, Matrix3x2fc matrix,
                int startX, int startY, int stopY, int endX, int endY, int colorStart, int colorStop, int colorEnd,
                @Nullable ScreenRect scissorArea) {
            this(pipeline, textureSetup, matrix, startX, startY, stopY, endX, endY, colorStart, colorStop, colorEnd, scissorArea, createBounds(startX, startY, endX, endY, matrix, scissorArea));
        }

        @Override
        public void setupVertices(VertexConsumer vertices) {
            vertices.vertex(matrix, endX, stopY).color(colorStop);
            vertices.vertex(matrix, endX, startY).color(colorStart);
            vertices.vertex(matrix, startX, startY).color(colorStart);
            vertices.vertex(matrix, startX, stopY).color(colorStop);
            vertices.vertex(matrix, startX, endY).color(colorEnd);
            vertices.vertex(matrix, endX, endY).color(colorEnd);
        }
    }

    @Nullable
    private static ScreenRect createBounds(int x0, int y0, int x1, int y1, Matrix3x2fc pose, @Nullable ScreenRect scissorArea) {
        ScreenRect screenRect = new ScreenRect(x0, y0, x1 - x0, y1 - y0).transformEachVertex(pose);
        return scissorArea != null ? scissorArea.intersection(screenRect) : screenRect;
    }
}
