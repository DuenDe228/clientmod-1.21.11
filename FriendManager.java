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

public class FriendManager {
    private final Set<String> names = new LinkedHashSet<>();
    private boolean enabled = true;

    private Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("friendinv.txt");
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

    public synchronized void clear() {
        names.clear();
        save();
    }

    public synchronized boolean contains(String nick) {
        for (String n : names) {
            if (n.equalsIgnoreCase(nick)) return true;
        }
        return false;
    }

    public synchronized List<String> names() {
        return new ArrayList<>(names);
    }

    public boolean isEnabled() {
        return enabled;
    }

    public synchronized void setEnabled(boolean value) {
        enabled = value;
        save();
    }

    public synchronized boolean toggle() {
        enabled = !enabled;
        save();
        return enabled;
    }

    public synchronized void load() {
        names.clear();
        try {
            Path f = file();
            if (!Files.exists(f)) return;
            for (String line : Files.readAllLines(f, StandardCharsets.UTF_8)) {
                line = line.trim();
                if (line.equals("#disabled")) enabled = false;
                else if (!line.isEmpty() && !line.startsWith("#")) names.add(line);
            }
        } catch (IOException ignored) {
        }
    }

    private void save() {
        try {
            List<String> lines = new ArrayList<>();
            if (!enabled) lines.add("#disabled");
            lines.addAll(names);
            Files.write(file(), lines, StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }
}
