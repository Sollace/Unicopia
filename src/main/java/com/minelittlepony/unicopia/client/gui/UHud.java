package com.minelittlepony.unicopia.client.gui;

import java.util.List;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import com.minelittlepony.unicopia.*;
import com.minelittlepony.unicopia.ability.*;
import com.minelittlepony.unicopia.ability.magic.spell.effect.CustomisedSpellType;
import com.minelittlepony.unicopia.ability.magic.spell.effect.SpellType;
import com.minelittlepony.unicopia.client.render.spell.DarkVortexSpellRenderer;
import com.minelittlepony.unicopia.client.sound.*;
import com.minelittlepony.unicopia.entity.ItemTracker;
import com.minelittlepony.unicopia.entity.effect.EffectUtils;
import com.minelittlepony.unicopia.entity.effect.SunBlindnessStatusEffect;
import com.minelittlepony.unicopia.entity.effect.UEffects;
import com.minelittlepony.unicopia.entity.player.Pony;
import com.minelittlepony.unicopia.item.AmuletItem;
import com.minelittlepony.unicopia.item.GlassesItem;
import com.minelittlepony.unicopia.item.UItems;
import com.minelittlepony.unicopia.util.TypedActionResult;
import com.minelittlepony.unicopia.util.math.CylindricalCoords;
import com.mojang.blaze3d.pipeline.RenderPipeline;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.input.Input;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.util.math.random.Random;

public class UHud {

    public static final UHud INSTANCE = new UHud();

    public static final Identifier HUD_TEXTURE = Unicopia.id("textures/gui/hud.png");
    public static final int HUD_TEXTURE_SIZE = 128;

    public static final int PRIMARY_SLOT_SIZE = 49;

    private static final float EQUIPPED_GEMSTONE_SCALE = 0.7F;

    public TextRenderer font;

    final MinecraftClient client = MinecraftClient.getInstance();

    private final List<Slot> slots = List.of(
        new ManaRingSlot(this, AbilitySlot.PRIMARY, AbilitySlot.PASSIVE, 0, 0),
        new Slot(this, AbilitySlot.SECONDARY, AbilitySlot.SECONDARY, 30, -10),
        new Slot(this, AbilitySlot.TERTIARY, AbilitySlot.TERTIARY, 43, 10)
    );
    public final LevitatingItemActionWheel levitatingItemActions = new LevitatingItemActionWheel();

    @Nullable
    private Text message;
    private int messageTime;

    int xDirection;

    @Nullable
    private LoopingSoundInstance<PlayerEntity> heartbeatSound;
    @Nullable
    private LoopingSoundInstance<PlayerEntity> partySound;

    private boolean prevPointed;
    private boolean prevReplacing;
    private SpellType<?> focusedType = SpellType.empty();

    public void render(InGameHud hud, DrawContext context, RenderTickCounter tickCounter) {
        if (client.player == null) {
            return;
        }

        int scaledWidth = context.getScaledWindowWidth();
        int scaledHeight = context.getScaledWindowHeight();
        var matrices = context.getMatrices();

        Pony pony = Pony.of(client.player);

        float tickDelta = tickCounter.getTickProgress(false);

        matrices.pushMatrix();
        renderViewEffects(pony, context, tickDelta);
        matrices.popMatrix();

        if (client.currentScreen instanceof HidesHud || client.player.isSpectator() || client.options.hudHidden) {
            return;
        }

        font = client.textRenderer;

        HudPosition hudPos = Unicopia.getConfig().hudPosition.get();
        HudPosition.Alignment armAlignment = client.player.getMainArm() == Arm.LEFT ? HudPosition.Alignment.START : HudPosition.Alignment.END;
        if (hudPos == HudPosition.OFF_HAND) {
            armAlignment = armAlignment.opposite();
        }

        xDirection = hudPos.getHorizontal().or(armAlignment.opposite()).opposite().getSignum();

        levitatingItemActions.render(context, tickDelta);

        matrices.pushMatrix();
        matrices.translate(scaledWidth / 2, scaledHeight / 2);

        float flapCooldown = pony.getPhysics().getFlapCooldown(tickDelta);
        if (flapCooldown > 0) {
            float angle = MathHelper.TAU * flapCooldown;
            DrawableUtil.drawArc(context, 3, 6, -angle / 2F, angle, 0x888888AF);
        }

        matrices.popMatrix();
        matrices.pushMatrix();

        int hudX = hudPos.getHorizontal().pick(2, scaledWidth - 50, ((scaledWidth - 50) / 2) + (109 * armAlignment.getSignum()));
        int hudY = hudPos.getVertical().pick(12, scaledHeight - 50, scaledHeight - 50);
        if (hudPos == HudPosition.BOTTOM_CENTER) {
            hudY -= 22;
        }

        float exhaustion = pony.getMagicalReserves().getExhaustion().getPercentFill();

        if (exhaustion > 0.5F || EquinePredicates.RAGING.test(client.player)) {
            Random rng = client.world.random;
            hudX += rng.nextFloat() - 0.5F;
            hudY += rng.nextFloat() - 0.5F;
        }

        // TODO: 1.21.5 -> 1.21.11 Gui layering
        matrices.translate(hudX, hudY/*, OVERLAY_Z_INDEX*/);

        AbilityDispatcher abilities = pony.getAbilities();

        if (message != null && messageTime > 0) {
            renderMessage(context, tickDelta);
        }

        boolean swap = client.options.sneakKey.isPressed();

        slots.forEach(slot -> slot.renderBackground(context, abilities, swap, tickDelta));

        int currentPage = Unicopia.getConfig().hudPage.get();
        int maxPages = pony.getAbilities().getMaxPage();

        Ability<?> ability = pony.getAbilities().getStat(AbilitySlot.PRIMARY)
                .getAbility(currentPage)
                .orElse(null);
        boolean canCast = ability == Abilities.CAST.value() || ability == Abilities.KIRIN_CAST.value() || ability == Abilities.SHOOT.value();

        if (canCast) {
            matrices.pushMatrix();
            matrices.translate(PRIMARY_SLOT_SIZE / 2F, PRIMARY_SLOT_SIZE / 2F);
            boolean first = !pony.asEntity().isSneaking();
            TypedActionResult<CustomisedSpellType<?>> inHand = pony.getCharms().getSpellInHand(false);
            boolean replacing = inHand.result().isAccepted() && pony.getAbilities().getStat(AbilitySlot.PRIMARY).getActiveAbility().isEmpty();
            if (first != prevPointed || replacing != prevReplacing || inHand.value().type() != focusedType) {
                focusedType = inHand.value().type();
                prevPointed = first;
                prevReplacing = replacing;
                setMessage(ability.getName(pony));
            }
            int baseAngle = xDirection < 0 ? 100 : 0;
            int secondAngleDif = xDirection * 30;
            matrices.rotate((baseAngle + 37 + (first ? 0 : secondAngleDif)) * MathHelper.RADIANS_PER_DEGREE);
            matrices.translate(-23, 0);
            matrices.rotate(-26 * MathHelper.RADIANS_PER_DEGREE);
            matrices.scale(0.8F, 0.8F);
            int u = replacing ? 16 : 3;
            context.drawTexture(RenderPipelines.GUI_TEXTURED, HUD_TEXTURE, 0, 0, u, 120, 13, 7, HUD_TEXTURE_SIZE, HUD_TEXTURE_SIZE);
            matrices.popMatrix();
        }

        slots.forEach(slot -> slot.renderLabel(context, abilities, tickDelta));

        if (xDirection < 0) {
            matrices.translate(-48, 0);
        }

        if (maxPages > 0) {
            DrawableUtil.drawScaledText(context, Text.literal((currentPage + 1) + "/" + (maxPages + 1)), 44, 38, 0.5F, Colors.WHITE);
            //down
            context.drawTexture(RenderPipelines.GUI_TEXTURED, HUD_TEXTURE, 42, 43, 52, currentPage == 0 ? 6 : 0, 6, 6, HUD_TEXTURE_SIZE, HUD_TEXTURE_SIZE);
            //up
            context.drawTexture(RenderPipelines.GUI_TEXTURED, HUD_TEXTURE, 48, 43, 57, currentPage < maxPages ? 0 : 6, 8, 6, HUD_TEXTURE_SIZE, HUD_TEXTURE_SIZE);
        }

        matrices.popMatrix();

        if (canCast) {
            matrices.pushMatrix();
            if (xDirection < 0) {
                hudX += PRIMARY_SLOT_SIZE / 2F - 8;
            }
            SpellIconRenderer.renderSpell(context, pony.getCharms().getEquippedSpell(Hand.MAIN_HAND), hudX + 10 - xDirection * 13, hudY + 2, EQUIPPED_GEMSTONE_SCALE);
            SpellIconRenderer.renderSpell(context, pony.getCharms().getEquippedSpell(Hand.OFF_HAND), hudX + 8 - xDirection * 2, hudY - 6, EQUIPPED_GEMSTONE_SCALE);
            matrices.popMatrix();
        }
    }

    private void renderMessage(DrawContext context, float tickDelta) {
        float time = messageTime - tickDelta;
        int progress = Math.min(255, (int)(time * 255F / 20F));

        if (progress > 8) {
            int color = ColorHelper.withAlpha(progress, Colors.WHITE);

            HudPosition hudPos = Unicopia.getConfig().hudPosition.get();

            int messageWidth = font.getWidth(message);
            int messageX = hudPos.getHorizontal().pick(0, 25 - messageWidth/2, -messageWidth + 45, 25 - messageWidth/2);
            int messageY = hudPos.getVertical().pick(55, -17, -17, -17);
            context.drawText(font, message, messageX, messageY, color, true);
        }
    }



    protected void renderViewEffects(Pony pony, DrawContext context, float tickDelta) {

        float vortexDistortion = DarkVortexSpellRenderer.getCameraDistortion();

        int scaledWidth = context.getScaledWindowWidth();
        int scaledHeight = context.getScaledWindowHeight();

        if (vortexDistortion > 25) {
            context.fill(RenderPipelines.END_PORTAL, 0, 0, scaledWidth, scaledHeight, 0);
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(scaledWidth / 2, scaledHeight / 2);
            DrawableUtil.drawArc(context, 0, 20, 0, MathHelper.TAU, 0x000000FF);
            context.getMatrices().popMatrix();
            return;
        } else if (vortexDistortion > 0) {
            context.fill(0, 0, scaledWidth, scaledHeight, (int)((Math.min(20, vortexDistortion) / 20F) * 255) << 24);
        }

        boolean hasEffect = client.player.hasStatusEffect(UEffects.SUN_BLINDNESS);

        ItemStack glasses = GlassesItem.getForEntity(client.player).stack();

        if (hasEffect || (!glasses.isIn(UTags.Items.PROTECTS_BAT_PONY_EYES) && pony.getObservedSpecies() == Race.BAT && SunBlindnessStatusEffect.hasSunExposure(client.player))) {
            float i = hasEffect ? (client.player.getStatusEffect(UEffects.SUN_BLINDNESS).getDuration() - tickDelta) / SunBlindnessStatusEffect.MAX_DURATION : 0;

            float pulse = (1 + (float)Math.sin(client.player.age / 108F)) * 0.25F;

            float strength = MathHelper.clamp(pulse + i, 0.3F, 1F);

            int alpha1 = (int)(strength * 205);
            int alpha2 = (int)(alpha1 * 0.6F);
            int color = 0xFFFFFF;

            if (hasEffect) {
                GradientUtil.fillRadialGradient(context, 0, 0, scaledWidth, scaledHeight,
                        color | (alpha1 << 24),
                        color | (alpha2 << 24), 1);
            } else {
                GradientUtil.fillVerticalGradient(context, 0, 0, scaledHeight / 2, scaledWidth, scaledHeight,
                        color | (alpha1 << 24),
                        color | (alpha2 << 24),
                        color | (alpha1 << 24));
            }
        }

        if (glasses.isIn(UTags.Items.TINTED_SHADES)) {
            if (GlassesItem.isCoolAndHasShades(client.player)) {
                final int delay = 7;
                final int current = client.player.age / delay;
                final int tint = DyeColor.byIndex(current % DyeColor.values().length).getSignColor();
                context.fillGradient(0, 0, scaledWidth, scaledHeight, 0x1F000000 | tint, 0x5F000000 | tint);

                if (partySound == null || partySound.isDone()) {
                    client.getSoundManager().play(
                            partySound = new LoopingSoundInstance<>(client.player, GlassesItem::isCoolAndHasShades, USounds.Vanilla.MUSIC_DISC_PIGSTEP.value(), 1, 1, client.world.random)
                    );
                } else if (partySound != null) {
                    partySound.setMuted(false);
                }
            } else {
                if (partySound != null) {
                    partySound.setMuted(true);
                }
                context.fillGradient(0, 0, scaledWidth, scaledHeight, 0x0A000088, 0x7E000000);
            }
        } else {
            if (partySound != null) {
                partySound.setMuted(true);
            }
        }

        if (AmuletItem.isApplicable(client.player, UItems.ALICORN_AMULET)) {
            float radius = (float)pony.getArmour().getTicks(UItems.ALICORN_AMULET) / (5 * ItemTracker.DAYS);
            renderVignette(context, 0x000000, radius, radius, scaledWidth, scaledHeight);
        }

        float exhaustion = MathHelper.clamp(pony.getMagicalReserves().getExhaustion().getPercentFill(), 0, 0.6F);

        if (exhaustion > 0) {
            if (exhaustion > 0.5F && (heartbeatSound == null || heartbeatSound.isDone())) {
                client.getSoundManager().play(
                        heartbeatSound = new LoopingSoundInstance<>(client.player, player -> {
                            return partySound == null && Pony.of(player).getMagicalReserves().getExhaustion().getPercentFill() > 0.5F;
                        }, USounds.ENTITY_PLAYER_HEARTBEAT_LOOP, 1, 1, client.world.random)
                );
            }

            float rate = exhaustion > 0.5F ? 2.5F : 7F;
            float radius = (1 + (float)Math.sin(client.player.age / rate)) / 2F;

            renderVignette(context, 0x880000, exhaustion * radius, 0.1F + radius * 0.3F, scaledWidth, scaledHeight);
        }

        float anger = pony.getMagicalReserves().getCharge().getPercentFill();

        if (pony.getObservedSpecies() == Race.KIRIN && anger >= 1F) {
            float radius = (1 + (float)Math.sin(client.player.age / 25F)) / 5F;
            renderVignette(context, 0x000000, anger * radius, 0.1F + radius * 0.3F, scaledWidth, scaledHeight);
        }

        if (EquinePredicates.RAGING.test(client.player)) {
            context.fillGradient(0, 0, scaledWidth, scaledHeight / 4, 0xAAFF0000, 0x00FF0000);
            int alpha = 0x3A + (int)(125 * Math.abs(MathHelper.sin(client.player.age / 25F)));//3A
            context.fill(0, 0, scaledWidth, scaledHeight, 0x00FF0000 | (alpha << 24));
            context.fillGradient(0, (int)(scaledHeight / 1.5), scaledWidth, scaledHeight, 0x00FF0000, 0xAAFF0000);
        }

        if (pony.getPhysics().isFlyingSurvival) {
            renderVelocityOverlay(context, pony, tickDelta);
        }
    }

    private void renderVelocityOverlay(DrawContext context, Pony pony, float tickDelta) {
        final float effectStrength = (float)MathHelper.clamp(pony.getPhysics().getTrackedVelocity().length() / 15F, 0, 1);

        final int scaledWidth = context.getScaledWindowWidth();
        final int scaledHeight = context.getScaledWindowHeight();

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(scaledWidth / 2F, scaledHeight / 2F);
        context.state.addSimpleElement(new VelocityStreaks(
                RenderPipelines.GUI, TextureSetup.empty(), new Matrix3x2f(context.getMatrices()),
                22,
                scaledWidth, scaledHeight,
                0.05F + MathHelper.sin((pony.asEntity().age + tickDelta) / 3F) * 0.01F,
                effectStrength,
                MathHelper.cos((pony.asEntity().age + tickDelta) / 2F) * 6 + (effectStrength * scaledHeight / 2F),
                Math.max(scaledWidth, scaledHeight),
                effectStrength * (0.6F + Math.abs(MathHelper.sin((pony.asEntity().age + tickDelta) / 10F))),
                context.scissorStack.peekLast()
        ));
        context.getMatrices().popMatrix();

    }

    record VelocityStreaks(
        RenderPipeline pipeline, TextureSetup textureSetup,
        Matrix3x2fc matrix,
        float count, int scaledWidth, int scaledHeight, float wedgeAngle, float effectStrength, float innerRadiusPulse, float outerRadius, float alpha,
        @Nullable ScreenRect scissorArea
    ) implements SimpleGuiElementRenderState {
        @Override
        public @Nullable ScreenRect bounds() {
            return null;
        }

        @Override
        public void setupVertices(VertexConsumer vertices) {
            for (int i = 0; i < count; i++) {
                float angle = (MathHelper.TAU * i / count) - wedgeAngle * 0.5F;
                float innerRadius = Math.max(0, (scaledHeight / 2F) + (i % 2) * 72 + 14 * (1 - effectStrength) - innerRadiusPulse);
                float centerX = MathHelper.sin(angle) * innerRadius;
                float centerY = MathHelper.cos(angle) * innerRadius;

                vertices.vertex(matrix, centerX, centerY).color(1F, 1F, 1F, alpha * 0.3F);
                vertices.vertex(matrix, CylindricalCoords.getX(outerRadius, angle - wedgeAngle), CylindricalCoords.getY(outerRadius, angle - wedgeAngle)).color(1F, 1F, 1F, alpha);
                vertices.vertex(matrix, CylindricalCoords.getX(outerRadius, angle + wedgeAngle), CylindricalCoords.getY(outerRadius, angle + wedgeAngle)).color(1F, 1F, 1F, alpha);
                vertices.vertex(matrix, centerX, centerY).color(1F, 1F, 1F, alpha * 0.3F);
            }
        }
    }

    private void renderVignette(DrawContext context, int color, float alpha, float radius, int scaledWidth, int scaledHeight) {
        if (radius <= 0) {
            return;
        }

        color &= 0xFFFFFF;
        float alpha2 = MathHelper.clamp(radius - 1, 0, 1) * 255;
        float alpha1 = Math.max(alpha2, MathHelper.clamp(alpha * 2, 0, 1) * 205);
        GradientUtil.fillRadialGradient(context, 0, 0, scaledWidth, scaledHeight,
                color | (int)alpha1 << 24,
                color | (int)alpha2 << 24, Math.min(1, radius));
    }

    public void setMessage(Text message) {
        this.message = message;
        this.messageTime = 60;
    }

    public void tick() {
        if (!client.isPaused() && messageTime > 0) {
            messageTime--;
        }
        if (!client.isPaused() && client.player != null) {
            levitatingItemActions.tick(client, Pony.of(client.player));
        }
    }

    public boolean handleInput(Pony pony, Input input) {
        return levitatingItemActions.handleInput(input) || pony.getAcrobatics().isParalized();
    }

    void renderAbilityIcon(DrawContext context, AbilityDispatcher.Stat stat, int x, int y, int u, int v, int frameWidth, int frameHeight) {
        stat.getAbility(Unicopia.getConfig().hudPage.get()).ifPresent(ability -> {
            context.drawTexture(RenderPipelines.GUI_TEXTURED, ability.getIcon(Pony.of(client.player)), x, y, 0, 0, frameWidth, frameHeight, u, v);
        });
    }

    public static Identifier getHeartTexture(InGameHud.HeartType heartsType, Identifier vanillaTexture, boolean hardcore, boolean blinking, boolean half) {

        // TODO: Add heart textures for the amulet
        if (MinecraftClient.getInstance().player != null) {
            if (AmuletItem.isApplicable(MinecraftClient.getInstance().player, UItems.ALICORN_AMULET)) {
                if (heartsType == InGameHud.HeartType.CONTAINER) {
                //    return Unicopia.id("hud/heart/container_full");
                }
                //return Unicopia.id("hud/heart/withered_" + (half ? "half" : "full") + (blinking ? "_blinking" : ""));
            }
        }
        return vanillaTexture;
    }

    @Nullable
    public static InGameHud.HeartType getHeartsType(PlayerEntity player, InGameHud.HeartType vanillaHeartType) {
        if (AmuletItem.isApplicable(player, UItems.ALICORN_AMULET) || EffectUtils.isChangingRace(player)) {
            return InGameHud.HeartType.WITHERED;
        }

        if (EffectUtils.isPoisoned(player)) {
            return InGameHud.HeartType.POISONED;
        }

        return vanillaHeartType;
    }
}
