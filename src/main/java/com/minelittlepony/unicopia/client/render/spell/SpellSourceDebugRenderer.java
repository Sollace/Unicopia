package com.minelittlepony.unicopia.client.render.spell;

import com.minelittlepony.unicopia.ability.magic.Caster;
import com.minelittlepony.unicopia.ability.magic.SpellPredicate;
import com.minelittlepony.unicopia.entity.Living;
import com.minelittlepony.unicopia.entity.mob.CastSpellEntity;
import com.minelittlepony.unicopia.entity.player.Pony;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.DrawStyle;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.debug.DebugRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Colors;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.debug.DebugDataStore;
import net.minecraft.world.debug.gizmo.GizmoDrawing;

public class SpellSourceDebugRenderer implements DebugRenderer.Renderer {
    private final MinecraftClient client;

    public SpellSourceDebugRenderer(MinecraftClient client) {
        this.client = client;
    }

    @Override
    public void render(double cameraX, double cameraY, double cameraZ, DebugDataStore store, Frustum frustum, float tickProgress) {
        if (client.world != null) {
            for (Entity entity : client.world.getEntities()) {
                if (!entity.isInvisible()
                    && frustum.isVisible(entity.getBoundingBox())
                    && (entity != this.client.getCameraEntity() || client.options.getPerspective() != Perspective.FIRST_PERSON)) {

                    Caster<?> caster = Living.living(entity)  instanceof Pony p ? p : entity instanceof CastSpellEntity s ? s : null;

                    if (caster != null) {
                        drawHotspot(entity, caster, tickProgress);
                        drawSpellLabel(entity, caster);
                    }
                }
            }
        }
    }

    private void drawHotspot(Entity entity, Caster<?> caster, float tickProgress) {
        Vec3d pos = entity.getEntityPos();
        Vec3d lerpedPos = entity.getLerpedPos(tickProgress);
        Vec3d posJitter = lerpedPos.subtract(pos);
        GizmoDrawing.box(entity.getBoundingBox().offset(posJitter), DrawStyle.stroked(Colors.WHITE));

        Box boundingBox = Box.of(Vec3d.ZERO, 0.5, 0.5, 0.5);

        for (float i = -1; i < 1; i += 0.2F) {
            // TODO: 1.21.5 -> 1.21.11 Need a rotated box gizmo
            //matrices.push();
            float angle = i * entity.age * MathHelper.RADIANS_PER_DEGREE;
            //matrices.multiply(rotation.rotationXYZ(angle, angle, angle));
            //matrices.scale(i, i, i);
            GizmoDrawing.box(entity.getBoundingBox().offset(posJitter), DrawStyle.stroked(Colors.WHITE));
            //matrices.pop();
        }
    }


    private void drawSpellLabel(Entity entity, Caster<?> caster) {
        int i = 0;
        GizmoDrawing.entityLabel(entity, i++, caster.asEntity().getDisplayName().copy().append(" (" + Registries.ENTITY_TYPE.getId(caster.asEntity().getType()) + ")").getString(), Colors.WHITE, 0.48F);
        if (caster.getMaster() != null) {
            GizmoDrawing.entityLabel(entity, i++, Text.literal("Master: ").append(caster.getMaster().getDisplayName()).getString(), Colors.WHITE, 0.48F);
        }
        for (var spell : caster.getSpellSlot().stream(SpellPredicate.ALL).toList()) {
            GizmoDrawing.entityLabel(entity, i++, "UUID: " + spell.getUuid(), Colors.WHITE, 0.48F);
            GizmoDrawing.entityLabel(entity, i++, Text.literal("|>Type: ").append(Text.literal(spell.getTypeAndTraits().type().getId().toString()).styled(s -> s.withColor(spell.getTypeAndTraits().type().getColor()))).getString(), Colors.WHITE, 0.48F);
            GizmoDrawing.entityLabel(entity, i++, "|>Traits: " + spell.getTypeAndTraits().traits(), Colors.WHITE, 0.48F);
            int hasRendererColor = SpellEffectsRenderDispatcher.INSTANCE.getRenderer(spell) != null ? Colors.GREEN : Colors.RED;
            GizmoDrawing.entityLabel(entity, i++, "|>HasRenderer: " + (SpellEffectsRenderDispatcher.INSTANCE.getRenderer(spell) != null), hasRendererColor, 0.48F);
        }
    }

}
