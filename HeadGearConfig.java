package dev.clientmod.headgear;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class HeadGearConfig {
    public enum Durability {
        PERCENT("проценты"), NUMBER("прочность"), BAR("полоска"), OFF("выкл");

        public final String label;

        Durability(String label) {
            this.label = label;
        }
    }

    public boolean enabled = true;
    public float scale = 1.0f;
    public float height = 0.8f;
    public int maxDistance = 32;
    public boolean shrinkWithDistance = true;
    public boolean mainHand = true;
    public boolean offHand = true;
    public boolean armor = true;
    public boolean itemName = true;
    public boolean itemCount = true;
    public boolean background = true;
    public boolean showSelf = true;
    public Durability durability = Durability.PERCENT;
    public boolean waterAbove = true;
    public boolean waterHud = true;
    public boolean waterGuessNearest = false;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static HeadGearConfig instance = new HeadGearConfig();

    public static HeadGearConfig get() {
        return instance;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("headgear.json");
    }

    public static void load() {
        try {
            if (Files.exists(path())) {
                HeadGearConfig loaded = GSON.fromJson(Files.readString(path()), HeadGearConfig.class);
                if (loaded != null) {
                    if (loaded.durability == null) loaded.durability = Durability.PERCENT;
                    instance = loaded;
                }
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[ClientMod] Не удалось прочитать настройки HeadGear: " + e);
        }
    }

    public static void save() {
        try {
            Files.createDirectories(path().getParent());
            Files.writeString(path(), GSON.toJson(instance));
        } catch (IOException e) {
            System.err.println("[ClientMod] Не удалось сохранить настройки HeadGear: " + e);
        }
    }
}
