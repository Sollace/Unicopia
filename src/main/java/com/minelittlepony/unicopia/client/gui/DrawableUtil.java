package com.minelittlepony.unicopia.client.gui;

import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;
import org.joml.Matrix3x2fc;
import org.joml.Vector2f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

import com.minelittlepony.unicopia.Race;
import com.minelittlepony.unicopia.client.render.RenderLayers;
import com.minelittlepony.unicopia.util.math.CylindricalCoords;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.datafixers.util.Either;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.gui.render.state.special.SpecialGuiElementRenderState;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

public interface DrawableUtil {
    double PI = Math.PI;
    double TAU = Math.PI * 2;
    double NUM_RINGS = 300;
    double INCREMENT = TAU / NUM_RINGS;

    static void drawScaledText(DrawContext context, Text text, int x, int y, float size, int color) {
        Matrix3x2fStack matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(x, y);
        matrices.scale(size, size);
        context.drawText(MinecraftClient.getInstance().textRenderer, text, 0, 0, color, false);
        matrices.popMatrix();
    }

    static void drawScaledText(DrawContext context, String text, int x, int y, float size, int color) {
        Matrix3x2fStack matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(x, y);
        matrices.scale(size, size);
        context.drawText(MinecraftClient.getInstance().textRenderer, text, 0, 0, color, false);
        matrices.popMatrix();
    }

    static void renderItemIcon(DrawContext context, ItemStack stack, double x, double y, float scale) {
        Matrix3x2fStack matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate((float)x, (float)y);
        if (scale != 1) {
            matrices.scale(scale, scale);
        }
        context.drawItem(stack, 0, 0);
        matrices.popMatrix();
    }

    static void renderRaceIcon(DrawContext context, Race race, int x, int y, int size) {
        context.drawTexture(RenderPipelines.GUI_TEXTURED, race.getIcon(), x - size / 2, y - size / 2, 0, 0, 0, size, size, size, size);
    }

    static void drawLine(DrawContext context, int x1, int y1, int x2, int y2, int color) {
        context.state.addSimpleElement(new LineGuiElementRenderState(
                RenderPipelines.LINES_TRANSLUCENT,
                new Matrix3x2f(context.getMatrices()),
                x1, x2, y1, y2, color,
                context.scissorStack.peekLast()
        ));
    }

    /**
     * Renders a colored arc with notches.
     *
     * @param mirrorHorizontally Whether or not the arc must be mirrored across the horizontal plane. Will produce a bar that grows from the middle filling both sides.
     */
    static void drawNotchedArc(DrawContext context, double innerRadius, double outerRadius, double startAngle, double arcAngle, double notchAngle, double notchSpacing, int color) {
        if (Math.abs(arcAngle) < INCREMENT) {
            return;
        }

        arcAngle = Math.min(arcAngle, TAU - INCREMENT);

        if (Math.abs(arcAngle) < INCREMENT) {
            return;
        }

        context.state.addSimpleElement(new ArcSegment(
                RenderLayers.getMagicColored().getRenderPipeline(),
                Either.right(new Matrix3x2f(context.getMatrices())),
                startAngle, startAngle + arcAngle, innerRadius, outerRadius, color, notchAngle, notchSpacing,
                context.scissorStack.peekLast()
        ));
    }

    /**
     * Renders a colored arc.
     */
    static void drawArc(DrawContext context, double innerRadius, double outerRadius, double startAngle, double arcAngle, int color) {
        drawNotchedArc(context, innerRadius, outerRadius, startAngle, arcAngle, 0, 0, color);
    }

    static void submitNotchedArc(MatrixStack matrices, OrderedRenderCommandQueue queue, double innerRadius, double outerRadius, double startAngle, double arcAngle, double notchAngle, double notchSpacing, int color) {
        if (Math.abs(arcAngle) < INCREMENT) {
            return;
        }

        arcAngle = Math.min(arcAngle, TAU - INCREMENT);

        if (Math.abs(arcAngle) < INCREMENT) {
            return;
        }

        queue.submitCustom(matrices, RenderLayers.getMagicColored(), new ArcSegment(
                RenderLayers.getMagicColored().getRenderPipeline(),
                Either.left(matrices.peek()),
                startAngle, startAngle + arcAngle, innerRadius, outerRadius, color, notchAngle, notchSpacing,
                null
        ));
    }

    static void submitArc(MatrixStack matrices, OrderedRenderCommandQueue queue, double innerRadius, double outerRadius, double startAngle, double arcAngle, int color) {
        submitNotchedArc(matrices, queue, innerRadius, outerRadius, startAngle, arcAngle, 0, 0, color);
    }

    public record ArcSegment(
            RenderPipeline pipeline, Either<MatrixStack.Entry, Matrix3x2fc> matrix,
            double startAngle, double endAngle, double innerRadius, double outerRadius, int color,
            double notchAngle, double notchSpacing,
            @Nullable ScreenRect scissorArea
    ) implements SimpleGuiElementRenderState, OrderedRenderCommandQueue.Custom {

        @Override
        public void render(Entry matricesEntry, VertexConsumer vertexConsumer) {
            setupVertices(vertexConsumer);
        }

        @Override
        public void setupVertices(VertexConsumer vertices) {
            if (notchAngle > 0) {
                double notchBegin = startAngle;
                double endAngle = this.endAngle;
                while (notchBegin < endAngle) {
                    double notchEnd = Math.min(notchBegin + this.notchAngle, endAngle) - notchBegin;
                    if (Math.abs(notchAngle) < INCREMENT) {
                        return;
                    }
                    appendArcSegment(notchBegin, notchEnd, vertices);
                    notchBegin += notchAngle + notchSpacing;
                }
            } else {
                appendArcSegment(startAngle, endAngle, vertices);
            }
        }

        private void appendArcSegment(double from, double to, VertexConsumer vertices) {
            for (double angle = -from; angle >= -to; angle -= INCREMENT) {
                // center
                cylendricalVertex(vertices, matrix, innerRadius, angle, color);
                // point one
                cylendricalVertex(vertices, matrix, outerRadius, angle, color);
                // point two
                cylendricalVertex(vertices, matrix, outerRadius, angle + INCREMENT, color);
                // back to center
                cylendricalVertex(vertices, matrix, innerRadius, angle + INCREMENT, color);
            }
        }

        private static void cylendricalVertex(VertexConsumer bufferBuilder, Either<MatrixStack.Entry, Matrix3x2fc> matrix, double radius, double angle, int color) {
            if (matrix.right().isPresent()) {
                Vector2f pos = matrix.right().get().transformPosition(
                        CylindricalCoords.getY(radius, angle),
                        CylindricalCoords.getX(radius, angle),
                        new Vector2f());
                bufferBuilder.vertex(pos.x, pos.y, 0, color, 0, 0, OverlayTexture.DEFAULT_UV, LightmapTextureManager.MAX_LIGHT_COORDINATE, 0, 0, 0);
            } else {
                var pos = matrix.left().get().getPositionMatrix().transform(new Vector4f(
                        CylindricalCoords.getY(radius, angle),
                        CylindricalCoords.getX(radius, angle),
                        0,
                        1
                ));
                bufferBuilder.vertex(
                        pos.x, pos.y, pos.z, color, 0, 0,
                        OverlayTexture.DEFAULT_UV,
                        LightmapTextureManager.MAX_LIGHT_COORDINATE, 0, 0, 0);
            }
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.empty();
        }

        @Override
        public @Nullable ScreenRect bounds() {
            return null;
        }
    }

    public record LineGuiElementRenderState(
            RenderPipeline pipeline, Matrix3x2fc matrix,
            int x1, int x2, int y1, int y2, int color,
            @Nullable ScreenRect scissorArea,
            @Nullable ScreenRect bounds
    ) implements SimpleGuiElementRenderState {
        public LineGuiElementRenderState(RenderPipeline pipeline, Matrix3x2fc matrix,
            int x1, int x2, int y1, int y2, int color,
            @Nullable ScreenRect scissorArea) {
            this(pipeline, matrix, x1, x2, y1, y1, color, scissorArea, SpecialGuiElementRenderState.createBounds(x1, y1, x2, y2, scissorArea));
        }

        @Override
        public void setupVertices(VertexConsumer vertices) {
            vertices.vertex(matrix, x1, y1).color(color);
            vertices.vertex(matrix, x2, y2).color(color);
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.empty();
        }
    }
}
