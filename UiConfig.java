package dev.clientmod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class UiConfig {
    public enum AccentPreset {
        PURPLE("Фиолетовый", 0xFF7C4DFF),
        CYAN("Голубой", 0xFF00B8D4),
        EMERALD("Изумрудный", 0xFF00C853),
        CRIMSON("Малиновый", 0xFFFF1744),
        AMBER("Янтарный", 0xFFFF9100),
        PINK("Розовый", 0xFFF50057),
        INDIGO("Индиго", 0xFF3D5AFE),
        ICE("Ледяной", 0xFF90CAF9);

        public final String label;
        public final int argb;

        AccentPreset(String label, int argb) {
            this.label = label;
            this.argb = argb;
        }
    }

    public AccentPreset accent = AccentPreset.PURPLE;
    public float menuScale = 1.0f;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static UiConfig instance = new UiConfig();

    public static UiConfig get() {
        return instance;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("clientmod-ui.json");
    }

    public static void load() {
        try {
            if (Files.exists(path())) {
                UiConfig loaded = GSON.fromJson(Files.readString(path()), UiConfig.class);
                if (loaded != null) {
                    if (loaded.accent == null) loaded.accent = AccentPreset.PURPLE;
                    if (loaded.menuScale < 0.7f || loaded.menuScale > 1.4f) loaded.menuScale = 1.0f;
                    instance = loaded;
                }
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[ClientMod] Не удалось прочитать настройки меню: " + e);
        }
    }

    public static void save() {
        try {
            Files.createDirectories(path().getParent());
            Files.writeString(path(), GSON.toJson(instance));
        } catch (IOException e) {
            System.err.println("[ClientMod] Не удалось сохранить настройки меню: " + e);
        }
    }
}
