package dev.clientmod.friendinv;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class InvCache {
    private InvCache() {
    }

    public record Entry(String owner, int status, float health, List<ItemStack> stacks, long time) {
    }

    private static final Map<String, Entry> CACHE = new ConcurrentHashMap<>();
    private static final Map<String, Long> LAST_REQUEST = new ConcurrentHashMap<>();
    private static final Set<String> PENDING_PRINT = ConcurrentHashMap.newKeySet();

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    public static boolean serverHasMod() {
        return ClientPlayNetworking.canSend(Payloads.RequestC2S.ID);
    }

    public static Entry get(String name) {
        return CACHE.get(key(name));
    }

    public static void clear() {
        CACHE.clear();
        LAST_REQUEST.clear();
        PENDING_PRINT.clear();
    }

    public static void request(String name, boolean force) {
        if (!serverHasMod()) return;
        long now = System.currentTimeMillis();
        Long last = LAST_REQUEST.get(key(name));
        if (!force && last != null && now - last < 500) return;
        LAST_REQUEST.put(key(name), now);
        ClientPlayNetworking.send(new Payloads.RequestC2S(name));
    }

    public static void requestAndPrint(String name) {
        if (!serverHasMod()) {
            say("§e[FriendInv] §cНа этом сервере нет мода FriendInv — обмен полным инвентарём невозможен.");
            return;
        }
        PENDING_PRINT.add(key(name));
        request(name, true);
    }

    public static void onResponse(Payloads.InventoryS2C p) {
        Entry e = new Entry(p.owner(), p.status(), p.health(), new ArrayList<>(p.stacks()), System.currentTimeMillis());
        CACHE.put(key(p.owner()), e);
        if (PENDING_PRINT.remove(key(p.owner()))) {
            print(e);
        }
    }

    private static void say(String s) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) mc.player.sendMessage(Text.literal(s), false);
    }

    private static void print(Entry e) {
        if (e.status() == Payloads.OFFLINE) {
            say("§e[FriendInv] §f" + e.owner() + " не в сети.");
            return;
        }
        if (e.status() == Payloads.DENIED) {
            say("§e[FriendInv] §c" + e.owner()
                    + " не разрешил смотреть инвентарь (ему нужно: /friendinv allow <твой ник>).");
            return;
        }
        List<ItemStack> s = e.stacks();
        say("§e[FriendInv] §fИнвентарь §a" + e.owner() + " §7(HP " + Math.round(e.health() * 10f) / 10f + ")");
        say("§bБроня: §f" + describe(s, 39, 38, 37, 36));
        say("§bВторая рука: §f" + describe(s, 40));
        say("§bХотбар: §f" + describe(s, 0, 1, 2, 3, 4, 5, 6, 7, 8));
        int[] main = new int[27];
        for (int i = 0; i < 27; i++) main[i] = 9 + i;
        say("§bРюкзак: §f" + describe(s, main));
    }

    private static String describe(List<ItemStack> stacks, int... slots) {
        Map<String, Integer> sum = new LinkedHashMap<>();
        for (int i : slots) {
            if (i >= stacks.size()) continue;
            ItemStack st = stacks.get(i);
            if (st.isEmpty()) continue;
            sum.merge(st.getName().getString(), st.getCount(), Integer::sum);
        }
        if (sum.isEmpty()) return "пусто";
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Integer> en : sum.entrySet()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(en.getKey()).append(" x").append(en.getValue());
        }
        return sb.toString();
    }
}
