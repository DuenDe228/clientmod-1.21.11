package dev.clientmod.friendinv;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class ShareManager {
    private final Set<String> names = new LinkedHashSet<>();

    private Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("friendinv-share.txt");
    }

    public synchronized boolean add(String nick) {
        if (nick == null || nick.isBlank()) return false;
        for (String n : names) {
            if (n.equalsIgnoreCase(nick)) return false;
        }
        names.add(nick.trim());
        save();
        return true;
    }

    public synchronized boolean remove(String nick) {
        boolean removed = names.removeIf(n -> n.equalsIgnoreCase(nick));
        if (removed) save();
        return removed;
    }

    public synchronized List<String> names() {
        return new ArrayList<>(names);
    }

    public synchronized void load() {
        names.clear();
        try {
            Path f = file();
            if (!Files.exists(f)) return;
            for (String line : Files.readAllLines(f, StandardCharsets.UTF_8)) {
                line = line.trim();
                if (!line.isEmpty()) names.add(line);
            }
        } catch (IOException ignored) {
        }
    }

    private void save() {
        try {
            Files.write(file(), new ArrayList<>(names), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }
}
