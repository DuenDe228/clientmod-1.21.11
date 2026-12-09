package dev.clientmod;

import dev.clientmod.friendinv.EquipmentEvents;
import dev.clientmod.friendinv.FriendCommand;
import dev.clientmod.friendinv.FriendHud;
import dev.clientmod.friendinv.FriendManager;
import dev.clientmod.friendinv.InvCache;
import dev.clientmod.friendinv.Payloads;
import dev.clientmod.friendinv.ShareManager;
import dev.clientmod.glow.GlowConfig;
import dev.clientmod.glow.GlowManager;
import dev.clientmod.gui.UnifiedMenuScreen;
import dev.clientmod.headgear.HeadGearConfig;
import dev.clientmod.headgear.HeadRenderer;
import dev.clientmod.headgear.WaterCounter;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class ClientMod implements ClientModInitializer {
    public static final String MOD_ID = "clientmod";

    // Dynamic-FPS (Item Glow)
    public static GlowManager GLOW_MANAGER;

    // FriendInv
    public static final FriendManager FRIENDS = new FriendManager();
    public static final ShareManager SHARE = new ShareManager();
    public static volatile boolean FRIEND_EVENTS = true;

    private boolean altOWasDown = false;

    @Override
    public void onInitializeClient() {
        UiConfig.load();

        // 1. Dynamic-FPS (подсветка предметов)
        GlowConfig glowConfig = GlowConfig.loadOrCreate();
        GLOW_MANAGER = new GlowManager(glowConfig);

        // 2. FriendInv
        FRIENDS.load();
        SHARE.load();
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            if (!ModRuntime.isDisabled()) {
                FriendCommand.register(dispatcher);
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(Payloads.InventoryS2C.ID, (payload, ctx) -> {
            if (!ModRuntime.isDisabled()) {
                InvCache.onResponse(payload);
            }
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            if (!ModRuntime.isDisabled()) {
                sendShareList();
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            InvCache.clear();
            WaterCounter.reset();
        });
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof GameMenuScreen) {
                ScreenEvents.afterRender(screen).register((s, ctx, mouseX, mouseY, tickDelta) -> {
                    if (!ModRuntime.isDisabled()) {
                        FriendHud.render(ctx, s.height);
                    }
                });
            }
        });

        // 3. HeadGear
        HeadGearConfig.load();
        HudElementRegistry.addLast(Identifier.of(MOD_ID, "headgear_overlay"), (context, counter) -> {
            if (!ModRuntime.isDisabled()) {
                HeadRenderer.render(context, counter);
            }
        });
        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (!ModRuntime.isDisabled() && world.isClient()) {
                WaterCounter.onUse(player, world, hand);
            }
            return ActionResult.PASS;
        });

        // Единый тик и горячая клавиша Alt + O (Ctrl + O полностью удалён)
        ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);
    }

    private void onClientTick(MinecraftClient client) {
        if (ModRuntime.isDisabled()) {
            return;
        }

        GLOW_MANAGER.tick(client);
        WaterCounter.tick(client);

        long window = client.getWindow();
        boolean altHeld = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_LEFT_ALT)
                || InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_RIGHT_ALT);
        boolean oHeld = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_O);
        boolean comboDown = altHeld && oHeld;

        if (comboDown && !altOWasDown && client.currentScreen == null && client.player != null) {
            client.setScreen(new UnifiedMenuScreen(null));
        }
        altOWasDown = comboDown;
    }

    public static void sendShareList() {
        if (ModRuntime.isDisabled()) return;
        if (ClientPlayNetworking.canSend(Payloads.ShareListC2S.ID)) {
            ClientPlayNetworking.send(new Payloads.ShareListC2S(SHARE.names()));
        }
    }
}
