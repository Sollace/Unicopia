package com.minelittlepony.unicopia.client.gui;

import com.minelittlepony.common.client.gui.element.Button;
import com.minelittlepony.common.client.gui.sprite.ISprite;
import com.minelittlepony.common.client.gui.sprite.TextureSprite;
import com.minelittlepony.unicopia.Race;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.ColorHelper;

public class TribeButton extends Button {

    private final int screenWidth;
    private final Race race;

    public TribeButton(int x, int y, int screenWidth, Race race) {
        super(x, y, 70, 70);
        this.screenWidth = screenWidth;
        this.race = race;

        getStyle().setIcon(createSprite(race, (70 - 32) / 2, 0, 32)).setText(race.getTranslationKey());
    }

    @Override
    protected void renderBackground(DrawContext context, MinecraftClient mc, int mouseX, int mouseY) {
        int color = ColorHelper.getWhite(alpha);
        context.drawTexture(RenderPipelines.GUI_TEXTURED, TribeSelectionScreen.TEXTURE, getX()  - 3, getY() - 13, 0, 0, 76, 69, 76, 69,
                TribeSelectionScreen.TEXTURE_SIZE, TribeSelectionScreen.TEXTURE_SIZE, color
        );
        if (isSelected()) {
            context.drawTexture(RenderPipelines.GUI_TEXTURED, TribeSelectionScreen.TEXTURE, getX()  - 4, getY() - 14, 76, 0, 78, 71, 78, 71,
                    TribeSelectionScreen.TEXTURE_SIZE, TribeSelectionScreen.TEXTURE_SIZE, color
            );

            if (isFocused() && screenWidth > 0) {
                Identifier id = Race.REGISTRY.getId(race);
                context.drawCenteredTextWithShadow(getFont(),
                        Text.translatable("gui.unicopia.tribe_selection.describe." + id.getNamespace() + "." + id.getPath()), screenWidth / 2, getY() + height,
                        color
                );
            }
        }
    }

    public static ISprite createSprite(Race race, int x, int y, int size) {
        return new TextureSprite()
            .setPosition(x, y)
            .setSize(size, size)
            .setTextureSize(size, size)
            .setTexture(race.getIcon());
    }
}