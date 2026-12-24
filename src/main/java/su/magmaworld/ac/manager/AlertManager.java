package su.magmaworld.ac.manager;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import su.magmaworld.ac.MagmaACPlugin;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AlertManager {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final MagmaACPlugin plugin;
    private final Set<UUID> disabledAlerts = ConcurrentHashMap.newKeySet();
    private final ConcurrentHashMap<String, Long> lastAlertTime = new ConcurrentHashMap<>();
    private final ExecutorService logIo = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "MagmaAC-LogWriter");
        t.setDaemon(true);
        return t;
    });
    private final File logFile;

    public AlertManager(MagmaACPlugin plugin) {
        this.plugin = plugin;
        File dir = new File(plugin.getDataFolder(), "logs");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        this.logFile = new File(dir, "violations.log");
    }

    public boolean toggleAlerts(Player staff) {
        UUID id = staff.getUniqueId();
        if (disabledAlerts.contains(id)) {
            disabledAlerts.remove(id);
            return true;
        }
        disabledAlerts.add(id);
        return false;
    }

    public boolean hasAlertsEnabled(Player staff) {
        return staff.hasPermission("magmaac.alerts") && !disabledAlerts.contains(staff.getUniqueId());
    }

    public void sendAlert(Player suspect, String checkName, double vl, String details) {
        long cooldown = plugin.getConfig().getLong("alerts.cooldown-ms", 1200L);
        String key = suspect.getUniqueId() + ":" + checkName;
        long now = System.currentTimeMillis();
        Long prev = lastAlertTime.get(key);
        if (prev != null && now - prev < cooldown) {
            return;
        }
        lastAlertTime.put(key, now);

        int ping = Math.max(0, suspect.getPing());
        String template = plugin.getConfig().getString(
                "alerts.format",
                "§5§lMagmaAC §8| §f{player} §7зафейлил §d{check} §8(§7VL: §f{vl}§8, §7ping: §f{ping}ms§8) §8[§7{details}§8]"
        );
        double highlightVl = plugin.getConfig().getDouble("alerts.highlight-vl", 15.0);

        String formatted = template
                .replace("{player}", suspect.getName())
                .replace("{check}", checkName)
                .replace("{vl}", String.format("%.1f", vl))
                .replace("{ping}", String.valueOf(ping))
                .replace("{details}", details);

        if (vl >= highlightVl) {
            formatted = formatted + " §c[HIGH]";
        }

        final String finalMsg = formatted;
        Bukkit.getOnlinePlayers().stream()
                .filter(this::hasAlertsEnabled)
                .forEach(staff -> staff.sendMessage(finalMsg));

        if (plugin.getConfig().getBoolean("settings.log-to-console", true)) {
            plugin.getLogger().info(stripColor(finalMsg));
        }

        if (plugin.getConfig().getBoolean("settings.log-to-file", true)) {
            String line = "[" + LocalDateTime.now().format(TIME_FORMAT) + "] " + stripColor(finalMsg);
            logIo.execute(() -> appendLine(line));
        }
    }

    private void appendLine(String line) {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(logFile, StandardCharsets.UTF_8, true))) {
            writer.write(line);
            writer.newLine();
        } catch (IOException e) {
            plugin.getLogger().warning("Не удалось записать лог античита: " + e.getMessage());
        }
    }

    private String stripColor(String input) {
        return input.replaceAll("§[0-9a-fk-orx]", "");
    }

    public void shutdown() {
        logIo.shutdown();
    }
}
