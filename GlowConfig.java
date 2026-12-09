package dev.clientmod.glow;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Formatting;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class GlowConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("dynamic-fps.json");

    public boolean enabled = true;
    public List<String> itemNames = new ArrayList<>();
    public String colorName = Formatting.WHITE.name();

    public Formatting getColor() {
        try {
            Formatting f = Formatting.byName(colorName);
            if (f != null && f.isColor()) {
                return f;
            }
        } catch (Exception ignored) {
        }
        return Formatting.WHITE;
    }

    public static GlowConfig loadOrCreate() {
        if (Files.exists(PATH)) {
            try (Reader reader = Files.newBufferedReader(PATH, StandardCharsets.UTF_8)) {
                GlowConfig loaded = GSON.fromJson(reader, GlowConfig.class);
                if (loaded != null) {
                    if (loaded.itemNames == null) loaded.itemNames = new ArrayList<>();
                    if (loaded.colorName == null) loaded.colorName = Formatting.WHITE.name();
                    return loaded;
                }
            } catch (IOException | RuntimeException e) {
                System.err.println("[ClientMod] Failed to read dynamic-fps config: " + e);
            }
        }
        GlowConfig fresh = defaultConfig();
        fresh.save();
        return fresh;
    }

    public void save() {
        try {
            Files.createDirectories(PATH.getParent());
            try (Writer writer = Files.newBufferedWriter(PATH, StandardCharsets.UTF_8)) {
                GSON.toJson(this, writer);
            }
        } catch (IOException e) {
            System.err.println("[ClientMod] Failed to save dynamic-fps config: " + e);
        }
    }

    public static GlowConfig defaultConfig() {
        GlowConfig config = new GlowConfig();
        config.enabled = true;
        config.colorName = Formatting.WHITE.name();
        config.itemNames = new ArrayList<>(List.of(
                "Unicorn Horn",
                "Railotron",
                "Sword of Life",
                "Glove of Endurance",
                "Reaper's Scythe",
                "Excalibur",
                "Mjolnir",
                "Ravager's Horn",
                "Villager's Staff",
                "Bow of Artemis",
                "Bow of Time",
                "Shrinker",
                "Shadow Blade",
                "Sculk Crossbow",
                "Scythe of Death",
                "Heavenly Sword",
                "Emerald Blade",
                "Trident of Poseidon",
                "Spider Blade",
                "Orbital Cannon",
                "Light Mace",
                "Laser",
                "Mirror Sword",
                "Hypnosis Wand",
                "Ludo Sword",
                "Frost Sword",
                "Dragon Katana",
                "Bloody Sword",
                "Bloody Mace",
                "Bloody Harpoon",
                "Sword of Midas"
        ));
        return config;
    }
}
