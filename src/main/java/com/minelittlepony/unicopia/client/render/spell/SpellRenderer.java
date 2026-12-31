package com.minelittlepony.unicopia.client.render.spell;

import java.util.UUID;

import org.joml.Quaternionf;

import com.minelittlepony.unicopia.EquinePredicates;
import com.minelittlepony.unicopia.ability.magic.Caster;
import com.minelittlepony.unicopia.ability.magic.spell.Spell;
import com.minelittlepony.unicopia.ability.magic.spell.TimedSpell;
import com.minelittlepony.unicopia.ability.magic.spell.effect.CustomisedSpellType;
import com.minelittlepony.unicopia.client.gui.DrawableUtil;
import com.minelittlepony.unicopia.client.render.entity.state.CasterState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.util.Colors;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

public abstract class SpellRenderer<T extends Spell, S extends SpellRenderer.SpellRenderState> {
    public static final SpellRenderer<?, ?> DEFAULT = new SpellRenderer<>() {
        @Override
        public SpellRenderState createRenderState() {
            return new SpellRenderState();
        }
    };

    protected final MinecraftClient client = MinecraftClient.getInstance();

    private final S state = createRenderState();

    public final S getAndUpdateRenderState(T spell, CasterState casterState, Caster<?> caster, float tickDelta) {
        updateRenderState(spell, state, casterState, caster, tickDelta);
        return state;
    }

    public void updateRenderState(T spell, S state, CasterState casterState, Caster<?> caster, float tickDelta) {
        state.casterState = casterState;
        state.uuid = spell.getUuid();
        state.type = spell.getTypeAndTraits();
        if (EquinePredicates.IS_CASTER.test(client.player) && !(casterState.isCamera || casterState.isProjectile)) {
            client.getItemModelManager().updateForNonLivingEntity(state.gemState, state.type.getDefaultStack(), ItemDisplayContext.FIXED, caster.asEntity());
        } else {
            state.gemState.clear();
        }
    }

    public abstract S createRenderState();

    public boolean shouldRenderEffectPass(int pass) {
        return true;
    }

    public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, S spell, int light) {
        if (!state.gemState.isEmpty()) {
            renderGemstone(matrices, queue, spell, light);
        }
    }

    private void renderGemstone(MatrixStack matrices, OrderedRenderCommandQueue queue, S spell, int light) {
        matrices.push();
        float scale = 1/8F;
        matrices.scale(scale, scale, scale);

        transformGemstone(matrices, queue, spell);
        matrices.push();
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(spell.casterState.entityState.age));

        spell.gemState.render(matrices, queue, light, OverlayTexture.DEFAULT_UV, 0);
        matrices.pop();

        if (spell instanceof TimedSpell timed) {
            if (spell.casterState.gemYaw != 0) {
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(spell.casterState.gemYaw));
            }
            renderCountdown(matrices, queue, timed, spell.casterState.entityState.age);
        }

        matrices.pop();
    }

    protected void renderCountdown(MatrixStack matrices, OrderedRenderCommandQueue queue, TimedSpell spell, float tickDelta) {
        float radius = 0.6F;
        float timeRemaining = spell.getTimer().getPercentTimeRemaining(tickDelta);

        matrices.push();
        matrices.multiply(client.getEntityRenderDispatcher().camera.getRotation().invert(new Quaternionf()));

        DrawableUtil.submitArc(matrices, queue, radius, radius + 0.3F, 0, DrawableUtil.TAU * timeRemaining,
                ColorHelper.lerp(MathHelper.clamp(timeRemaining * 4, 0, 1), Colors.BLUE, Colors.WHITE)
        );
        matrices.pop();
    }

    protected void transformGemstone(MatrixStack matrices, OrderedRenderCommandQueue queue, S spell) {
        float y = spell.casterState.isPlacement ? 1 : -spell.casterState.entityState.height;
        matrices.translate(0, y * 8 + MathHelper.sin(spell.casterState.entityState.age / 3F) * 0.2F, 0);
    }

    public static class SpellRenderState {
        public CasterState casterState;
        public UUID uuid;
        public CustomisedSpellType<?> type;

        public final ItemRenderState gemState = new ItemRenderState();
    }
}
