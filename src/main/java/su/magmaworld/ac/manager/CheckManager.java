package su.magmaworld.ac.manager;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import su.magmaworld.ac.MagmaACPlugin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class CheckManager {

    public enum EngineMode {
        LEARNING,
        LIVE
    }

    private final MagmaACPlugin plugin;
    private final AlertManager alertManager;
    private final Map<UUID, Map<String, Double>> violations = new ConcurrentHashMap<>();
    private volatile boolean enabled = true;
    private volatile EngineMode engineMode = EngineMode.LEARNING;

    public CheckManager(MagmaACPlugin plugin, AlertManager alertManager) {
        this.plugin = plugin;
        this.alertManager = alertManager;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public EngineMode getEngineMode() {
        return engineMode;
    }

    public void setEngineMode(EngineMode engineMode) {
        this.engineMode = engineMode;
    }

    public boolean isTrained() {
        if (plugin.getProfileManager() == null) {
            return false;
        }
        int minLegit = plugin.getConfig().getInt("training.min-legit-hits", 200);
        int minCheat = plugin.getConfig().getInt("training.min-cheat-hits", 100);
        return plugin.getProfileManager().getLegitHitsTotal() >= minLegit
                && plugin.getProfileManager().getCheatHitsTotal() >= minCheat;
    }

    public void flag(Player player, String checkName, double addVl, String details) {
        if (!enabled) {
            return;
        }
        if (player.hasPermission("magmaac.bypass")) {
            return;
        }

        double minTps = plugin.getConfig().getDouble("settings.min-tps", 18.5);
        double[] tps = Bukkit.getTPS();
        if (tps.length > 0 && tps[0] < minTps) {
            return;
        }

        if (engineMode != EngineMode.LIVE) {
            if (plugin.getConfig().getBoolean("training.auto-live-when-ready", false) && isTrained()) {
                engineMode = EngineMode.LIVE;
                plugin.getLogger().info("MagmaAC набрал базу обучения и перешёл в LIVE-режим.");
            } else {
                return;
            }
        }

        Map<String, Double> playerVl = violations.computeIfAbsent(player.getUniqueId(), k -> new ConcurrentHashMap<>());
        double newVl = playerVl.merge(checkName, addVl, Double::sum);

        if (plugin.getProfileManager() != null) {
            plugin.getProfileManager().recordFlag(player, checkName, newVl);
        }

        alertManager.sendAlert(player, checkName, newVl, details);

        if (plugin.getConfig().getBoolean("kick.enabled", true)) {
            double kickThreshold = plugin.getConfig().getDouble("kick.vl-threshold", 25.0);
            int maxPing = plugin.getConfig().getInt("kick.max-ping", 250);
            int ping = Math.max(0, player.getPing());

            if (newVl >= kickThreshold && ping <= maxPing) {
                playerVl.put(checkName, 0.0);

                String rawReason = plugin.getConfig().getString(
                        "kick.reason",
                        "§5§lMagmaAC\n\n§fОбнаружена подозрительная активность\n§7Проверка: §d{check}"
                ).replace("{check}", checkName);

                String staffMsg = plugin.getConfig().getString(
                        "kick.staff-notify",
                        "§5§lMagmaAC §8| §f{player} §cкикнут §7за §d{check} §8(§7VL: §f{vl}§8, §7ping: §f{ping}ms§8)"
                )
                        .replace("{player}", player.getName())
                        .replace("{check}", checkName)
                        .replace("{vl}", String.format("%.1f", newVl))
                        .replace("{ping}", String.valueOf(ping));

                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!player.isOnline()) {
                        return;
                    }
                    player.kick(Component.text(rawReason));
                    Bukkit.getOnlinePlayers().stream()
                            .filter(alertManager::hasAlertsEnabled)
                            .forEach(staff -> staff.sendMessage(staffMsg));
                    if (plugin.getConfig().getBoolean("settings.log-to-console", true)) {
                        plugin.getLogger().info(staffMsg.replaceAll("§[0-9a-fk-orx]", ""));
                    }
                });
            }
        }
    }

    public void decay(Player player, String checkName, double amount) {
        if (!enabled || !plugin.getConfig().getBoolean("decay.enabled", true)) {
            return;
        }
        Map<String, Double> playerVl = violations.get(player.getUniqueId());
        if (playerVl == null) {
            return;
        }
        playerVl.computeIfPresent(checkName, (k, v) -> Math.max(0.0, v - amount));
    }

    public void clearViolations(UUID uuid) {
        violations.remove(uuid);
    }

    public Map<String, Double> getViolations(UUID uuid) {
        return violations.getOrDefault(uuid, Map.of());
    }
}
