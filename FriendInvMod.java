package dev.clientmod.friendinv;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class FriendInvMod implements ModInitializer {
    private static final Map<UUID, Set<String>> ALLOWED = new ConcurrentHashMap<>();

    @Override
    public void onInitialize() {
        Payloads.register();

        ServerPlayNetworking.registerGlobalReceiver(Payloads.ShareListC2S.ID, (payload, ctx) -> {
            Set<String> set = new HashSet<>();
            for (String n : payload.names()) {
                if (set.size() >= 64) break;
                if (n != null && n.length() <= 32) set.add(n.toLowerCase(Locale.ROOT));
            }
            ALLOWED.put(ctx.player().getUuid(), set);
        });

        ServerPlayNetworking.registerGlobalReceiver(Payloads.RequestC2S.ID, (payload, ctx) -> {
            ServerPlayerEntity viewer = ctx.player();
            String wanted = payload.target();
            ServerPlayerEntity target = ctx.server().getPlayerManager().getPlayer(wanted);

            if (target == null) {
                ServerPlayNetworking.send(viewer,
                        new Payloads.InventoryS2C(wanted, Payloads.OFFLINE, 0f, List.of()));
                return;
            }

            String viewerName = viewer.getName().getString().toLowerCase(Locale.ROOT);
            boolean self = target.getUuid().equals(viewer.getUuid());
            boolean allowed = self || ALLOWED.getOrDefault(target.getUuid(), Set.of()).contains(viewerName);
            String targetName = target.getName().getString();

            if (!allowed) {
                ServerPlayNetworking.send(viewer,
                        new Payloads.InventoryS2C(targetName, Payloads.DENIED, 0f, List.of()));
                return;
            }

            PlayerInventory inv = target.getInventory();
            List<ItemStack> stacks = new ArrayList<>(41);
            for (int i = 0; i < 41; i++) {
                stacks.add(i < inv.size() ? inv.getStack(i).copy() : ItemStack.EMPTY);
            }
            ServerPlayNetworking.send(viewer,
                    new Payloads.InventoryS2C(targetName, Payloads.OK, target.getHealth(), stacks));
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                ALLOWED.remove(handler.getPlayer().getUuid()));
    }
}
