package su.magmaworld.ac.manager;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import su.magmaworld.ac.MagmaACPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class ReportManager {

    public record ReportEntry(String reporter, String reason, long timestamp) {}

    private final MagmaACPlugin plugin;
    private final Map<String, List<ReportEntry>> reportsByTarget = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastReportTime = new ConcurrentHashMap<>();

    public ReportManager(MagmaACPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean canReport(Player sender, long cooldownSeconds) {
        long now = System.currentTimeMillis();
        Long last = lastReportTime.get(sender.getUniqueId());
        return last == null || (now - last) >= cooldownSeconds * 1000L;
    }

    public long getRemainingCooldown(Player sender, long cooldownSeconds) {
        Long last = lastReportTime.get(sender.getUniqueId());
        if (last == null) {
            return 0L;
        }
        long elapsed = (System.currentTimeMillis() - last) / 1000L;
        return Math.max(0L, cooldownSeconds - elapsed);
    }

    public void addReport(Player sender, String targetName, String reason) {
        String key = targetName.toLowerCase();
        reportsByTarget
                .computeIfAbsent(key, k -> new ArrayList<>())
                .add(new ReportEntry(sender.getName(), reason, System.currentTimeMillis()));
        lastReportTime.put(sender.getUniqueId(), System.currentTimeMillis());

        int count = getReportCount(targetName);
        String msg = "§5§lMagmaAC §8| §fРепорт на §d" + targetName
                + " §8(§5" + count + "§8) §7от §f" + sender.getName()
                + "§8: §f" + reason;

        Bukkit.getOnlinePlayers().stream()
                .filter(p -> p.hasPermission("magmaac.reports.view") || p.hasPermission("magmaac.admin"))
                .forEach(staff -> staff.sendMessage(msg));

        if (plugin.getConfig().getBoolean("settings.log-to-console", true)) {
            plugin.getLogger().info(msg.replaceAll("§[0-9a-fk-orx]", ""));
        }
    }

    public int getReportCount(String targetName) {
        List<ReportEntry> list = reportsByTarget.get(targetName.toLowerCase());
        return list == null ? 0 : list.size();
    }

    public List<ReportEntry> getReports(String targetName) {
        return reportsByTarget.getOrDefault(targetName.toLowerCase(), List.of());
    }

    public void clearReports(String targetName) {
        reportsByTarget.remove(targetName.toLowerCase());
    }

    public List>> getSortedTargets() {
        List>> list = new ArrayList<>();
        for (Map.Entry<String, List<ReportEntry>> entry : reportsByTarget.entrySet()) {
            if (!entry.getValue().isEmpty()) {
                list.add(entry);
            }
        }
        list.sort((a, b) -> Integer.compare(b.getValue().size(), a.getValue().size()));
        return list;
    }
}
