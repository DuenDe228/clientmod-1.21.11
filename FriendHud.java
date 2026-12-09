package dev.clientmod.friendinv;

import dev.clientmod.ClientMod;
import dev.clientmod.ModRuntime;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;

import java.util.List;

public class FriendHud {
    private static final int SLOT = 18;
    private static final int PAD = 6;
    private static final int PANEL_W = SLOT * 9 + PAD * 2;
    private static final int PANEL_H = PAD + 12 + 12 + 4 + SLOT + 4 + SLOT * 4 + 2 + PAD;
    private static final int GAP = 6;
    private static final int X = 12;

    public static void render(DrawContext ctx, int screenHeight) {
        if (ModRuntime.isDisabled()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null) return;
        FriendManager fm = ClientMod.FRIENDS;
        if (!fm.isEnabled()) return;

        List<String> names = fm.names();
        if (names.isEmpty()) return;

        TextRenderer tr = mc.textRenderer;
        int x = X;
        int y = 8;

        for (String name : names) {
            if (y + PANEL_H > screenHeight - 8 && y > 8) {
                x += PANEL_W + GAP;
                y = 8;
            }

            InvCache.request(name, false);
            InvCache.Entry e = InvCache.get(name);
            boolean fresh = e != null && e.status() == Payloads.OK
                    && System.currentTimeMillis() - e.time() < 4000;

            ctx.fill(x, y, x + PANEL_W, y + PANEL_H, 0xE0141420);
            ctx.fill(x, y, x + PANEL_W, y + 1, 0xFF2A2A3C);

            ctx.fill(x + PAD, y + PAD + 2, x + PAD + 4, y + PAD + 6, fresh ? 0xFF55FF55 : 0xFF777777);
            ctx.drawText(tr, name, x + PAD + 8, y + PAD, fresh ? 0xFFFFFFFF : 0xFF888888, true);

            int hy = y + PAD + 12;

            PlayerEntity visible = find(mc, name);
            if (!fresh && visible != null) {
                drawVisible(ctx, tr, visible, x, y);
            } else if (!InvCache.serverHasMod()) {
                ctx.drawText(tr, "вне зоны видимости", x + PAD, hy, 0xFF777777, false);
            } else if (e == null) {
                ctx.drawText(tr, "ожидание данных...", x + PAD, hy, 0xFF777777, false);
            } else if (e.status() == Payloads.OFFLINE) {
                ctx.drawText(tr, "не в сети", x + PAD, hy, 0xFF777777, false);
            } else if (e.status() == Payloads.DENIED) {
                ctx.drawText(tr, "не разрешил (/friendinv allow)", x + PAD, hy, 0xFFAA5555, false);
            } else {
                drawInventory(ctx, tr, e, x, y);
            }
            y += PANEL_H + GAP;
        }
    }

    private static void drawInventory(DrawContext ctx, TextRenderer tr, InvCache.Entry e, int x, int y) {
        int hy = y + PAD + 12;
        int full = Math.round(e.health() / 2f);
        for (int i = 0; i < 10; i++) {
            ctx.drawText(tr, "♥", x + PAD + i * 8, hy, i < full ? 0xFFFF3B3B : 0xFF3A3A44, false);
        }

        List<ItemStack> s = e.stacks();

        int[] top = {39, 38, 37, 36, 40};
        int ay = hy + 12 + 4;
        for (int i = 0; i < top.length; i++) {
            slot(ctx, tr, s, top[i], x + PAD + i * SLOT, ay);
        }

        int gy = ay + SLOT + 4;
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                slot(ctx, tr, s, 9 + r * 9 + c, x + PAD + c * SLOT, gy + r * SLOT);
            }
        }
        int hotY = gy + 3 * SLOT + 2;
        for (int c = 0; c < 9; c++) {
            slot(ctx, tr, s, c, x + PAD + c * SLOT, hotY);
        }
    }

    private static void drawVisible(DrawContext ctx, TextRenderer tr, PlayerEntity p, int x, int y) {
        int hy = y + PAD + 12;
        int full = Math.round(p.getHealth() / 2f);
        for (int i = 0; i < 10; i++) {
            ctx.drawText(tr, "♥", x + PAD + i * 8, hy, i < full ? 0xFFFF3B3B : 0xFF3A3A44, false);
        }
        ItemStack[] stacks = {
                p.getEquippedStack(EquipmentSlot.HEAD),
                p.getEquippedStack(EquipmentSlot.CHEST),
                p.getEquippedStack(EquipmentSlot.LEGS),
                p.getEquippedStack(EquipmentSlot.FEET),
                p.getMainHandStack(),
                p.getOffHandStack()
        };
        int ay = hy + 12 + 4;
        for (int i = 0; i < stacks.length; i++) {
            int sx = x + PAD + i * SLOT;
            ctx.fill(sx, ay, sx + SLOT - 1, ay + SLOT - 1, 0x40FFFFFF);
            if (!stacks[i].isEmpty()) {
                ctx.drawItem(stacks[i], sx, ay);
                ctx.drawStackOverlay(tr, stacks[i], sx, ay);
            }
        }
        ctx.drawText(tr, "виден только вид на игроке:", x + PAD, ay + SLOT + 6, 0xFF777777, false);
        ctx.drawText(tr, "броня и руки (полный инвентарь —", x + PAD, ay + SLOT + 16, 0xFF777777, false);
        ctx.drawText(tr, "только с модом на сервере)", x + PAD, ay + SLOT + 26, 0xFF777777, false);
    }

    private static PlayerEntity find(MinecraftClient mc, String name) {
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p != mc.player && p.getName().getString().equalsIgnoreCase(name)) return p;
        }
        return null;
    }

    private static void slot(DrawContext ctx, TextRenderer tr, List<ItemStack> s, int idx, int sx, int sy) {
        ctx.fill(sx, sy, sx + SLOT - 1, sy + SLOT - 1, 0x40FFFFFF);
        if (idx < s.size()) {
            ItemStack st = s.get(idx);
            if (!st.isEmpty()) {
                ctx.drawItem(st, sx, sy);
                ctx.drawStackOverlay(tr, st, sx, sy);
            }
        }
    }
}
