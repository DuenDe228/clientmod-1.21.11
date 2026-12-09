package dev.clientmod;

import dev.clientmod.glow.GlowManager;
import dev.clientmod.headgear.WaterCounter;
import net.minecraft.client.MinecraftClient;

/**
 * Управляет состоянием жизни мода в текущей сессии игры.
 * При вызове disableUntilRestart() мод полностью отключается до перезапуска Minecraft.
 */
public final class ModRuntime {
    private static volatile boolean disabledUntilRestart = false;

    private ModRuntime() {
    }

    public static boolean isDisabled() {
        return disabledUntilRestart;
    }

    public static void disableUntilRestart(MinecraftClient client) {
        disabledUntilRestart = true;
        if (ClientMod.GLOW_MANAGER != null && client != null && client.world != null) {
            ClientMod.GLOW_MANAGER.releaseAll(client.world);
        }
        WaterCounter.reset();
        if (client != null) {
            client.setScreen(null);
        }
    }
}
