package com.minelittlepony.unicopia.client.render.spell;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.jetbrains.annotations.Nullable;
import com.minelittlepony.unicopia.Unicopia;
import com.minelittlepony.unicopia.ability.magic.spell.Spell;
import com.minelittlepony.unicopia.ability.magic.spell.effect.SpellType;
import com.minelittlepony.unicopia.client.render.entity.state.CasterState;
import com.minelittlepony.unicopia.client.render.spell.SpellRenderer.SpellRenderState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.SynchronousResourceReloader;
import net.minecraft.util.Identifier;

public class SpellEffectsRenderDispatcher implements SynchronousResourceReloader {
    public static final SpellEffectsRenderDispatcher INSTANCE = new SpellEffectsRenderDispatcher();
    public static final Identifier ID = Unicopia.id("spell_renderers");
    private static final Map<SpellType<?>, SpellRendererFactory<?>> REGISTRY = new HashMap<>();

    public static <T extends Spell> void register(SpellType<T> type, SpellRendererFactory<? super T> rendererFactory) {
        REGISTRY.put(type, rendererFactory);
    }

    static {
        register(SpellType.SHIELD, ShieldSpellRenderer::new);
        register(SpellType.DARK_VORTEX, DarkVortexSpellRenderer::new);
        register(SpellType.BUBBLE, BubbleSpellRenderer::new);
        register(SpellType.PORTAL, PortalSpellRenderer::new);
        register(SpellType.RAINBOOM, EmptySpellRenderer::new);
    }

    @Nullable
    private Map<SpellType<?>, SpellRenderer<?, ?>> renderers = Map.of();
    private final MinecraftClient client = MinecraftClient.getInstance();

    private SpellEffectsRenderDispatcher() {}

    @SuppressWarnings("unchecked")
    public <S extends Spell> SpellRenderer<S, ?> getRenderer(S spell) {
        return (SpellRenderer<S, ?>)renderers.getOrDefault(spell.getTypeAndTraits().type(), SpellRenderer.DEFAULT);
    }

    @SuppressWarnings("unchecked")
    public <S extends SpellRenderState> SpellRenderer<?, S> getRenderer(S spell) {
        Objects.requireNonNull(spell.type);
        return (SpellRenderer<?, S>)renderers.getOrDefault(spell.type.type(), SpellRenderer.DEFAULT);
    }

    public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, SpellRenderState spell) {
        var renderer = getRenderer(spell);

        if (renderer != SpellRenderer.DEFAULT) {
            client.getBufferBuilders().getEntityVertexConsumers().draw();
            renderer.render(matrices, queue, spell, light);
        }
    }

    public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, CasterState caster) {
        if (caster.entityState.shadowPieces.isEmpty()) {
            return;
        }

        caster.spells.forEach(spell -> {
            var renderer = getRenderer(spell);
            if (renderer != SpellRenderer.DEFAULT) {
                client.getBufferBuilders().getEntityVertexConsumers().draw();
                renderer.render(matrices, queue, spell, light);
            }
        });
    }

    @Override
    public void reload(ResourceManager manager) {
        renderers = REGISTRY.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().create()));
    }
}
