package dev.anvilcraft.ping.util;

import com.mojang.blaze3d.platform.InputConstants;
import dev.anvilcraft.lib.v2.wheel.client.input.WheelScreenController;
import dev.anvilcraft.ping.MiddleKeyPing;
import dev.anvilcraft.ping.client.MiddleKeyPingClient;
import dev.anvilcraft.ping.network.payload.EntityPingPayload;
import dev.anvilcraft.ping.network.payload.PositionPingPayload;
import dev.anvilcraft.ping.client.wheel.WheelMenu;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import org.jspecify.annotations.Nullable;

@EventBusSubscriber(modid = MiddleKeyPing.MOD_ID, value = Dist.CLIENT)
public class PingUtil {
    private static final WheelScreenController CONTROLLER = new WheelScreenController();
    private static final PingPress PRESS = new PingPress();
    private static @Nullable Screen holdScreen;

    public static void send(Vec3 position, PingType pingType) {
        if (pingType == PingType.UNIFORM) {
            pingType = PingType.GENERIC;
        }
        sendToServerIfSupported(new PositionPingPayload(Component.empty(), position, pingType));
    }


    public static void sendEntity(Entity entity, PingType pingType) {
        if (pingType == PingType.UNIFORM) {
            pingType = PingType.GENERIC;
        }
        sendToServerIfSupported(new EntityPingPayload(Component.empty(), entity.getUUID(), pingType));
    }

    private static void sendToServerIfSupported(CustomPacketPayload payload) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection == null || !connection.hasChannel(payload.type())) {
            return;
        }
        ClientPacketDistributor.sendToServer(payload);
    }

    public static final KeyMapping.Category CATEGORY = new KeyMapping.Category(MiddleKeyPing.of("middle_key_ping"));

    public static final KeyMapping UNIFORM_PING_KEY = new KeyMapping(
        "key.middle_key_ping.uniform",
        InputConstants.Type.MOUSE,
        InputConstants.MOUSE_BUTTON_MIDDLE,
        PingUtil.CATEGORY
    );

    public static final KeyMapping GENERIC_PING_KEY = new KeyMapping(
        "key.middle_key_ping.generic",
        InputConstants.Type.KEYBOARD,
        InputConstants.UNKNOWN.getValue(),
        PingUtil.CATEGORY
    );

    public static final KeyMapping WARNING_PING_KEY = new KeyMapping(
        "key.middle_key_ping.warning",
        InputConstants.Type.KEYBOARD,
        InputConstants.UNKNOWN.getValue(),
        PingUtil.CATEGORY
    );

    public static final KeyMapping GOTO_PING_KEY = new KeyMapping(
        "key.middle_key_ping.goto",
        InputConstants.Type.KEYBOARD,
        InputConstants.UNKNOWN.getValue(),
        PingUtil.CATEGORY
    );

    public static final KeyMapping ENEMY_PING_KEY = new KeyMapping(
        "key.middle_key_ping.enemy",
        InputConstants.Type.KEYBOARD,
        InputConstants.UNKNOWN.getValue(),
        PingUtil.CATEGORY
    );

    @SubscribeEvent
    public static void registerKeyMapping(RegisterKeyMappingsEvent event) {
        event.registerCategory(PingUtil.CATEGORY);
        event.register(UNIFORM_PING_KEY);
        event.register(GENERIC_PING_KEY);
        event.register(WARNING_PING_KEY);
        event.register(GOTO_PING_KEY);
        event.register(ENEMY_PING_KEY);
    }


    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            PRESS.cancel();
            holdScreen = null;
            return;
        }
        long gameTime = client.level.getGameTime();
        if (PRESS.openWheel(gameTime, client.gui.screen() != null && client.gui.screen() != holdScreen)) {
            CONTROLLER.onHoldKeyPressed(WheelMenu.PING_WHEEL);
            holdScreen = client.gui.screen();
        }
        MiddleKeyPingClient.tick(gameTime);
        if (PingUtil.hasScreen()) {
            return;
        }
        PingType key = null;
        if (GENERIC_PING_KEY.consumeClick()) {
            key = PingType.GENERIC;
        } else if (WARNING_PING_KEY.consumeClick()) {
            key = PingType.WARNING;
        } else if (GOTO_PING_KEY.consumeClick()) {
            key = PingType.GOTO;
        } else if (ENEMY_PING_KEY.consumeClick()) {
            key = PingType.ENEMY;
        }
        if (key == null) {
            return;
        }
        PingUtil.sendPing(key);
    }

    @SubscribeEvent
    public static void onKeyInput(InputEvent.Key event) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || !PingUtil.UNIFORM_PING_KEY.matches(event.getKeyEvent())) {
            return;
        }
        PingUtil.processPress(client, event.getAction());
    }

    @SubscribeEvent
    public static void onKeyInput(InputEvent.MouseButton.Post event) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || !UNIFORM_PING_KEY.matchesMouse(
            new MouseButtonEvent(0, 0, event.getMouseButtonInfo()))) {
            return;
        }
        PingUtil.processPress(client, event.getAction());
    }

    private static void processPress(Minecraft client, int action) {
        if (client.level == null) {
            return;
        }
        if (action == InputConstants.RELEASE) {
            switch (PRESS.release(client.gui.screen() != null && client.gui.screen() != holdScreen)) {
                case WHEEL -> CONTROLLER.onHoldKeyReleased();
                case PING -> PingUtil.sendPing(PingType.UNIFORM);
                case NONE -> {
                }
            }
            holdScreen = null;
            return;
        }
        if (!PingUtil.hasScreen() && action == InputConstants.PRESS) {
            PRESS.start(client.level.getGameTime());
        }
    }

    private static boolean hasScreen() {
        return Minecraft.getInstance().gui.screen() != null;
    }

    public static void sendPing(PingType key) {
        Minecraft client = Minecraft.getInstance();
        Entity camera = client.getCameraEntity();
        if (camera == null) {
            return;
        }
        HitResult pick = HitUtil.pick(
            camera,
            MiddleKeyPingClient.CONFIG.getMaxPingDistance(),
            MiddleKeyPingClient.CONFIG.isAllowPingEmpty(),
            MiddleKeyPingClient.CONFIG.isAllowPingPicked()
        );
        if (pick == null) {
            return;
        }
        Vec3 location = pick.getLocation();
        if (pick.getType() == HitResult.Type.ENTITY && pick instanceof EntityHitResult entityHitResult) {
            Entity entity = entityHitResult.getEntity();
            if (key == PingType.UNIFORM && !entity.getType().getCategory().isFriendly()) {
                PingUtil.sendEntity(entity, PingType.ENEMY);
                return;
            }
            PingUtil.sendEntity(entity, key);
            return;
        } else {
            location = location.add(camera.getEyePosition().subtract(location).normalize().scale(0.025d));
        }
        PingUtil.send(location, key);
    }
}
