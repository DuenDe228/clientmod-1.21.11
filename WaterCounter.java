package dev.clientmod.headgear;

import dev.clientmod.ModRuntime;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

public class WaterCounter {
    private static final class Placement {
        int ticks = 10;
    }

    private static final class Pickup {
        final UUID owner;
        final int bucketsBefore;
        int ticks = 40;

        Pickup(UUID owner, int bucketsBefore) {
            this.owner = owner;
            this.bucketsBefore = bucketsBefore;
        }
    }

    private static final Map<UUID, Integer> COUNTS = new HashMap<>();
    private static final Map<UUID, Item[]> HELD = new HashMap<>();
    private static final Map<UUID, Placement> PLACEMENTS = new HashMap<>();
    private static final Map<BlockPos, UUID> OWNERS = new HashMap<>();
    private static final Map<BlockPos, Pickup> PICKUPS = new HashMap<>();
    private static World lastWorld;

    public static int count(UUID id) {
        return COUNTS.getOrDefault(id, 0);
    }

    public static int total() {
        return COUNTS.values().stream().mapToInt(Integer::intValue).sum();
    }

    public static void reset() {
        COUNTS.clear();
        clearTracking();
    }

    private static void clearTracking() {
        HELD.clear();
        PLACEMENTS.clear();
        OWNERS.clear();
        PICKUPS.clear();
    }

    public static void onUse(PlayerEntity player, World world, Hand hand) {
        if (ModRuntime.isDisabled()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (player != client.player || !player.getStackInHand(hand).isOf(Items.BUCKET)) return;

        BlockPos pos = lookedAtWater(world, player, player.getBlockInteractionRange());
        if (pos == null || PICKUPS.containsKey(pos)) return;

        UUID owner = OWNERS.get(pos);
        if (owner == null && HeadGearConfig.get().waterGuessNearest) owner = nearestOther(client, pos);
        if (owner != null) PICKUPS.put(pos, new Pickup(owner, waterBuckets(player)));
    }

    public static void tick(MinecraftClient client) {
        if (ModRuntime.isDisabled() || client.world == null || client.player == null) return;
        if (client.world != lastWorld) {
            lastWorld = client.world;
            clearTracking();
        }

        for (PlayerEntity player : client.world.getPlayers()) {
            if (player == client.player) continue;
            Item main = player.getMainHandStack().getItem();
            Item off = player.getOffHandStack().getItem();
            Item[] before = HELD.put(player.getUuid(), new Item[]{main, off});
            if (before == null) continue;
            if ((before[0] == Items.WATER_BUCKET && main == Items.BUCKET)
                    || (before[1] == Items.WATER_BUCKET && off == Items.BUCKET)) {
                PLACEMENTS.put(player.getUuid(), new Placement());
            }
        }

        Iterator<Map.Entry<UUID, Placement>> placements = PLACEMENTS.entrySet().iterator();
        while (placements.hasNext()) {
            Map.Entry<UUID, Placement> entry = placements.next();
            PlayerEntity player = client.world.getPlayerByUuid(entry.getKey());
            BlockPos pos = player == null ? null : lookedAtWater(client.world, player, 5.5);
            if (pos != null) OWNERS.putIfAbsent(pos, entry.getKey());
            if (pos != null || --entry.getValue().ticks <= 0) placements.remove();
        }

        int buckets = waterBuckets(client.player);
        Iterator<Map.Entry<BlockPos, Pickup>> pickups = PICKUPS.entrySet().iterator();
        while (pickups.hasNext()) {
            Map.Entry<BlockPos, Pickup> entry = pickups.next();
            Pickup pickup = entry.getValue();
            boolean gone = !isWaterSource(client.world, entry.getKey());
            if (gone && buckets > pickup.bucketsBefore) {
                COUNTS.merge(pickup.owner, 1, Integer::sum);
                OWNERS.remove(entry.getKey());
                pickups.remove();
            } else if (--pickup.ticks <= 0) {
                pickups.remove();
            }
        }

        OWNERS.keySet().removeIf(pos -> !PICKUPS.containsKey(pos) && !isWaterSource(client.world, pos));
    }

    private static boolean isWaterSource(World world, BlockPos pos) {
        return world.getFluidState(pos).isIn(FluidTags.WATER) && world.getFluidState(pos).isStill();
    }

    private static BlockPos lookedAtWater(World world, PlayerEntity player, double range) {
        Vec3d start = player.getCameraPosVec(1.0f);
        Vec3d end = start.add(player.getRotationVec(1.0f).multiply(range));
        BlockHitResult hit = world.raycast(new RaycastContext(start, end,
                RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.SOURCE_ONLY, player));
        if (hit.getType() != HitResult.Type.BLOCK || !isWaterSource(world, hit.getBlockPos())) return null;
        return hit.getBlockPos().toImmutable();
    }

    private static int waterBuckets(PlayerEntity player) {
        int count = 0;
        for (int i = 0; i < player.getInventory().size(); i++) {
            ItemStack stack = player.getInventory().getStack(i);
            if (stack.isOf(Items.WATER_BUCKET)) count += stack.getCount();
        }
        return count;
    }

    private static UUID nearestOther(MinecraftClient client, BlockPos pos) {
        UUID best = null;
        double bestDistance = 36;
        for (PlayerEntity player : client.world.getPlayers()) {
            if (player == client.player) continue;
            double distance = player.squaredDistanceTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = player.getUuid();
            }
        }
        return best;
    }
}
