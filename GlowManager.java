package dev.clientmod.glow;

import dev.clientmod.ModRuntime;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.Team;
import net.minecraft.util.Formatting;
import net.minecraft.world.World;

import java.util.HashSet;
import java.util.Set;

public final class GlowManager {
    private static final String TEAM_NAME = "clientmod_glow";

    private final Set<Integer> managedEntityIds = new HashSet<>();
    private GlowConfig config;
    private Formatting appliedColor;

    public GlowManager(GlowConfig config) {
        this.config = config;
    }

    public GlowConfig getConfig() {
        return config;
    }

    public void setConfig(GlowConfig config) {
        this.config = config;
        this.appliedColor = null;
    }

    public void invalidateColor() {
        this.appliedColor = null;
    }

    public void tick(MinecraftClient client) {
        ClientWorld world = client.world;
        if (world == null) {
            managedEntityIds.clear();
            appliedColor = null;
            return;
        }

        if (ModRuntime.isDisabled() || !config.enabled || config.itemNames.isEmpty()) {
            releaseAll(world);
            return;
        }

        Team team = getOrCreateTeam(world.getScoreboard());

        Set<Integer> stillMatching = new HashSet<>();
        for (Entity entity : world.getEntities()) {
            if (!(entity instanceof ItemEntity item)) {
                continue;
            }
            String plainName = item.getDisplayName().getString().trim();
            boolean matches = config.itemNames.contains(plainName);
            if (matches) {
                stillMatching.add(entity.getId());
                if (!entity.isGlowing()) {
                    entity.setGlowing(true);
                }
                world.getScoreboard().addScoreHolderToTeam(entity.getUuidAsString(), team);
            }
        }

        for (Integer id : managedEntityIds) {
            if (!stillMatching.contains(id)) {
                Entity entity = world.getEntityById(id);
                if (entity != null) {
                    entity.setGlowing(false);
                    world.getScoreboard().removeScoreHolderFromTeam(entity.getUuidAsString(), team);
                }
            }
        }

        managedEntityIds.clear();
        managedEntityIds.addAll(stillMatching);
    }

    private Team getOrCreateTeam(Scoreboard scoreboard) {
        Team team = scoreboard.getTeam(TEAM_NAME);
        if (team == null) {
            team = scoreboard.addTeam(TEAM_NAME);
        }
        Formatting desired = config.getColor();
        if (appliedColor != desired) {
            team.setColor(desired);
            appliedColor = desired;
        }
        return team;
    }

    public void releaseAll(World world) {
        if (world == null || managedEntityIds.isEmpty()) {
            managedEntityIds.clear();
            return;
        }
        Team team = world.getScoreboard().getTeam(TEAM_NAME);
        for (Integer id : managedEntityIds) {
            Entity entity = world.getEntityById(id);
            if (entity != null) {
                entity.setGlowing(false);
                if (team != null) {
                    world.getScoreboard().removeScoreHolderFromTeam(entity.getUuidAsString(), team);
                }
            }
        }
        managedEntityIds.clear();
    }
}
