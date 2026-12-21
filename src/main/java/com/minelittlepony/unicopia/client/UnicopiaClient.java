package com.minelittlepony.unicopia.client;

import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import com.minelittlepony.common.client.gui.element.Button;
import com.minelittlepony.common.event.ScreenInitCallback;
import com.minelittlepony.common.event.ScreenInitCallback.ButtonList;
import com.minelittlepony.unicopia.Race;
import com.minelittlepony.unicopia.Unicopia;
import com.minelittlepony.unicopia.client.gui.LanSettingsScreen;
import com.minelittlepony.unicopia.client.gui.ShapingBenchScreen;
import com.minelittlepony.unicopia.client.gui.UHud;
import com.minelittlepony.unicopia.client.gui.spellbook.SpellbookScreen;
import com.minelittlepony.unicopia.client.minelittlepony.MineLPDelegate;
import com.minelittlepony.unicopia.client.render.spell.SpellEffectsRenderDispatcher;
import com.minelittlepony.unicopia.container.*;
import com.minelittlepony.unicopia.entity.player.PlayerCamera;
import com.minelittlepony.unicopia.entity.player.Pony;
import com.minelittlepony.unicopia.network.handler.ClientNetworkHandlerImpl;
import com.minelittlepony.unicopia.server.world.Ether;
import com.minelittlepony.unicopia.server.world.ZapAppleStageStore;
import com.minelittlepony.unicopia.util.Lerp;
import com.minelittlepony.unicopia.util.MeteorlogicalUtil;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.OpenToLanScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreens;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.resource.ResourceType;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class UnicopiaClient implements ClientModInitializer {
    private static final Text PROGRAMMER_ART_NAME = Text.translatable("resourcepack.unicopia.programmer_art");

    private static UnicopiaClient instance;

    public static UnicopiaClient getInstance() {
        return instance;
    }

    @Nullable
    public static Pony getClientPony() {
        return Pony.of(MinecraftClient.getInstance().player);
    }

    public final Lerp tangentalSkyAngle = new Lerp(0, true);
    public final Lerp skyAngle = new Lerp(0, true);

    private ZapAppleStageStore.Stage zapAppleStage = ZapAppleStageStore.Stage.HIBERNATING;

    public static PlayerCamera getCamera() {
        PlayerEntity player = MinecraftClient.getInstance().player;

        if (player != null && MinecraftClient.getInstance().getCameraEntity() == player) {
            return Pony.of(player).getCamera();
        }

        return PlayerCamera.DEFAULT;
    }


    public static Vec3d getAdjustedSoundPosition(Vec3d pos, boolean isPositionRelative) {
        PlayerCamera cam = getCamera();
        if (cam == PlayerCamera.DEFAULT) {
            return pos;
        }
        var camera = MinecraftClient.getInstance().gameRenderer.getCamera();
        boolean firstPerson = MinecraftClient.getInstance().options.getPerspective().isFirstPerson();
        float fovEffectScale = MinecraftClient.getInstance().options.getFovEffectScale().getValue().floatValue();

        float roll = MathHelper.wrapDegrees(cam.calculateRoll(firstPerson, fovEffectScale));
        if (MathHelper.approximatelyEquals(Math.abs(roll), 0)) {
            return pos;
        }

        Vec3d cameraPos = camera.getCameraPos();
        Vec3d relativePos = isPositionRelative ? pos : pos.subtract(cameraPos);
        if (MathHelper.approximatelyEquals(relativePos.length(), 0)) {
            return pos;
        }
        Vec3d newPos = new Vec3d(relativePos.toVector3f().rotateAxis(roll * MathHelper.RADIANS_PER_DEGREE, 0, 1, 0));
        if (!isPositionRelative) {
            newPos = newPos.add(cameraPos);
        }

        return newPos;
    }

    public static Race getPreferredRace() {
        if (!Unicopia.getConfig().ignoreMineLP.get()
                && MinecraftClient.getInstance().player != null) {
            Race race = MineLPDelegate.getInstance().getPlayerPonyRace();

            if (race.isEquine()) {
                return race;
            }
        }

        return Unicopia.getConfig().preferredRace.get();
    }

    public UnicopiaClient() {
        instance = this;
    }

    public void setZapAppleStage(ZapAppleStageStore.Stage stage) {
        zapAppleStage = stage;
    }

    public ZapAppleStageStore.Stage getZapAppleStage() {
        return zapAppleStage;
    }

    private float getSkyAngleDelta(float tickDelta) {
        if (MinecraftClient.getInstance().world == null) {
            return 0;
        }
        float skyAngle = MeteorlogicalUtil.getRawSunAngle(MinecraftClient.getInstance().world);

        return skyAngle - this.skyAngle.getValue();
    }

    public Quaternionf getSkyRotation(float tickDelta) {
        return new Quaternionf().rotationXYZ(getSkyAngleDelta(tickDelta) * MathHelper.PI, tangentalSkyAngle.getValue() * MathHelper.RADIANS_PER_DEGREE, 0);
    }

    @Override
    public void onInitializeClient() {
        new ClientInteractionManager();
        new ClientNetworkHandlerImpl();

        KeyBindingsHandler.bootstrap();
        URenderers.bootstrap();

        HandledScreens.register(UScreenHandlers.SPELL_BOOK, SpellbookScreen::new);
        HandledScreens.register(UScreenHandlers.SHAPING_BENCH, ShapingBenchScreen::new);

        Unicopia.getConfig().skinFeatures.onChanged(features -> {
            Pony pony = getClientPony();
            if (pony != null) {
                pony.setSkinFeatures(features);
            }
        });
        Unicopia.getConfig().onChangedExternally(config -> {
            Pony pony = getClientPony();
            if (pony != null) {
                pony.setSkinFeatures(Unicopia.getConfig().skinFeatures.get());
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
        ClientTickEvents.END_WORLD_TICK.register(this::onWorldTick);
        ScreenInitCallback.EVENT.register(this::onScreenInit);

        FabricLoader.getInstance().getModContainer("unicopia").ifPresent(container -> {
            ResourceLoader.registerBuiltinPack(Unicopia.id("unicopia_programmer_art"), container, PROGRAMMER_ART_NAME, PackActivationType.NORMAL);
        });

        ResourceLoader.get(ResourceType.CLIENT_RESOURCES).registerReloader(SpellEffectsRenderDispatcher.ID, SpellEffectsRenderDispatcher.INSTANCE);
    }

    private void onTick(MinecraftClient client) {
        KeyBindingsHandler.INSTANCE.tick(client);
        UHud.INSTANCE.tick();
    }

    private void onWorldTick(ClientWorld world) {
        skyAngle.update(MeteorlogicalUtil.getRawSunAngle(world), 200);
        /*BlockPos pos = MinecraftClient.getInstance().getCameraEntity().getBlockPos();
        float tickDelta = MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(false);

        WeatherAccess wa = (WeatherAccess)world;

        @Nullable Float targetRainGradient = wa.isInRangeOfStorm(pos) ? (Float)1F : wa.isBelowCloudLayer(pos) ? null : (Float)0F;
        @Nullable Float targetThunderGradient = wa.isInRangeOfStorm(pos) ? (Float)1F : null;

        wa.setWeatherOverride(null, null);
        rainGradient.update(targetRainGradient == null ? world.getRainGradient(tickDelta) : targetRainGradient, 2000);

        wa.setWeatherOverride(1F, null);
        thunderGradient.update(targetThunderGradient == null ? world.getThunderGradient(tickDelta) : targetThunderGradient, 2000);

        wa.setWeatherOverride(
                rainGradient.isFinished() ? targetRainGradient : (Float)rainGradient.getValue(),
                thunderGradient.isFinished() ? targetThunderGradient : (Float)thunderGradient.getValue()
        );*/

        Ether.get(world).tick(world);
    }

    private void onScreenInit(Screen screen, ButtonList buttons) {
        if (screen instanceof OpenToLanScreen) {
            buttons.addButton(new Button(screen.width / 2 - 155, 130, 150, 20))
                    .onClick(b -> MinecraftClient.getInstance().setScreen(new LanSettingsScreen(screen)))
                    .getStyle().setText(Text.translatable("unicopia.options.title"));
        }
    }

}
