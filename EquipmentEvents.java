package dev.clientmod.friendinv;

import com.mojang.datafixers.util.Pair;
import dev.clientmod.ClientMod;
import dev.clientmod.ModRuntime;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.s2c.play.EntityEquipmentUpdateS2CPacket;
import net.minecraft.text.Text;

public final class EquipmentEvents {
    private EquipmentEvents() {
    }

    public static void handle(EntityEquipmentUpdateS2CPacket packet) {
        if (ModRuntime.isDisabled() || !ClientMod.FRIEND_EVENTS) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!mc.isOnThread() || mc.world == null || mc.player == null) return;

        Entity e = mc.world.getEntityById(packet.getEntityId());
        if (!(e instanceof PlayerEntity p) || p == mc.player) return;

        String name = p.getName().getString();
        if (!ClientMod.FRIENDS.contains(name)) return;

        for (Pair<EquipmentSlot, ItemStack> pair : packet.getEquipmentList()) {
            EquipmentSlot slot = pair.getFirst();
            String slotName = slotName(slot);
            if (slotName == null) continue;

            ItemStack before = p.getEquippedStack(slot);
            ItemStack after = pair.getSecond();
            if (before.getItem() == after.getItem()) continue;

            String from = before.isEmpty() ? "ничего" : before.getName().getString();
            String to = after.isEmpty() ? "ничего" : after.getName().getString();
            mc.player.sendMessage(Text.literal("§e[FriendInv] §a" + name + " §7(" + slotName + "): §f"
                    + from + " §7→ §f" + to), false);
        }
    }

    private static String slotName(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> "шлем";
            case CHEST -> "нагрудник";
            case LEGS -> "поножи";
            case FEET -> "ботинки";
            case MAINHAND -> "основная рука";
            case OFFHAND -> "вторая рука";
            default -> null;
        };
    }
}
