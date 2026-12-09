package dev.clientmod.headgear;

import dev.clientmod.ModRuntime;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

public class HeadRenderer {
    private static final int SLOT = 22;

    public static void render(DrawContext context, RenderTickCounter counter) {
        if (ModRuntime.isDisabled()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        HeadGearConfig c = HeadGearConfig.get();
        if (!c.enabled || client.world == null || client.player == null || client.options.hudHidden) return;

        if (c.waterHud) {
            context.drawTextWithShadow(client.textRenderer,
                    "Забрано воды: " + WaterCounter.total(), 4, 4, 0xFF55CCFF);
        }

        Camera camera = client.gameRenderer.getCamera();
        Vec3d cameraPos = camera.getCameraPos();
        Vec3d forward = Vec3d.fromPolar(camera.getPitch(), camera.getYaw());
        float tickDelta = counter.getTickProgress(false);

        for (PlayerEntity player : client.world.getPlayers()) {
            boolean self = player == client.player;
            if (self && (!c.showSelf || !camera.isThirdPerson())) continue;
            if (player.isSpectator() || player.isInvisible()) continue;
            if (!self && (player.isSneaking() || !client.player.canSee(player))) continue;

            Vec3d anchor = player.getLerpedPos(tickDelta).add(0, player.getHeight() + c.height, 0);
            Vec3d offset = anchor.subtract(cameraPos);
            double distance = offset.length();
            if (distance > c.maxDistance || offset.dotProduct(forward) <= 0.1) continue;

            Vec3d projected = client.gameRenderer.project(anchor);
            float x = (float) ((projected.x + 1) * 0.5 * context.getScaledWindowWidth());
            float y = (float) ((1 - projected.y) * 0.5 * context.getScaledWindowHeight());

            float scale = c.scale;
            if (c.shrinkWithDistance) scale *= MathHelper.clamp((float) (8.0 / distance), 0.4f, 1.0f);

            context.getMatrices().pushMatrix();
            context.getMatrices().translate(x, y);
            context.getMatrices().scale(scale, scale);
            drawPanel(context, client.textRenderer, player, c);
            context.getMatrices().popMatrix();
        }
    }

    private static void drawPanel(DrawContext context, TextRenderer font, PlayerEntity player, HeadGearConfig c) {
        ItemStack main = player.getMainHandStack();
        List<ItemStack> items = new ArrayList<>();
        if (c.mainHand) addIfPresent(items, main);
        if (c.armor) {
            addIfPresent(items, player.getEquippedStack(EquipmentSlot.HEAD));
            addIfPresent(items, player.getEquippedStack(EquipmentSlot.CHEST));
            addIfPresent(items, player.getEquippedStack(EquipmentSlot.LEGS));
            addIfPresent(items, player.getEquippedStack(EquipmentSlot.FEET));
        }
        if (c.offHand) addIfPresent(items, player.getOffHandStack());

        int y = 0;
        if (!items.isEmpty()) {
            int width = items.size() * SLOT;
            int height = 28;
            y = -height;
            if (c.background) context.fill(-width / 2 - 2, y, width / 2 + 2, 0, 0x80000000);
            int x = -width / 2;
            for (ItemStack stack : items) {
                drawStack(context, font, stack, x + 3, y + 2, c);
                x += SLOT;
            }
        }

        if (c.itemName && c.mainHand && !main.isEmpty()) {
            y -= 11;
            String name = main.getName().getString();
            if (c.itemCount && main.getCount() > 1) name += " x" + main.getCount();
            centered(context, font, name, y, 0xFFFFFFFF, c.background);
        }

        int water = WaterCounter.count(player.getUuid());
        if (c.waterAbove && water > 0) {
            y -= 11;
            centered(context, font, "Вода: " + water, y, 0xFF55CCFF, c.background);
        }
    }

    private static void addIfPresent(List<ItemStack> list, ItemStack stack) {
        if (!stack.isEmpty()) list.add(stack);
    }

    private static void centered(DrawContext context, TextRenderer font, String text, int y, int color,
                                 boolean background) {
        int half = font.getWidth(text) / 2;
        if (background) context.fill(-half - 2, y - 1, half + 3, y + 10, 0x80000000);
        context.drawTextWithShadow(font, text, -half, y, color);
    }

    private static void drawStack(DrawContext context, TextRenderer font, ItemStack stack, int x, int y, HeadGearConfig c) {
        context.drawItem(stack, x, y);

        if (c.itemCount && stack.getCount() > 1) {
            String count = String.valueOf(stack.getCount());
            context.drawStackOverlay(font, stack.copyWithCount(1), x, y, count);
        }

        if (!stack.isDamageable()) return;
        int left = stack.getMaxDamage() - stack.getDamage();
        float ratio = (float) left / stack.getMaxDamage();

        if (c.durability == HeadGearConfig.Durability.BAR) {
            context.fill(x + 2, y + 18, x + 15, y + 20, 0xFF000000);
            context.fill(x + 2, y + 18, x + 2 + Math.round(13 * ratio), y + 19,
                    0xFF000000 | stack.getItemBarColor());
        } else if (c.durability != HeadGearConfig.Durability.OFF) {
            String text = c.durability == HeadGearConfig.Durability.PERCENT
                    ? Math.round(ratio * 100) + "%"
                    : String.valueOf(left);
            int color = ratio > 0.5f ? 0xFF55FF55 : ratio > 0.2f ? 0xFFFFFF55 : 0xFFFF5555;
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(x + 8, y + 18);
            context.getMatrices().scale(0.75f, 0.75f);
            context.drawTextWithShadow(font, text, -font.getWidth(text) / 2, 0, color);
            context.getMatrices().popMatrix();
        }
    }
}
