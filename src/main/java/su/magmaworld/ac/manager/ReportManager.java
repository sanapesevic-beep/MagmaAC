package su.magmaworld.ac.manager;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import su.magmaworld.ac.MagmaACPlugin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class ReportManager {

    public static class ReportEntry {
        private final String reporter;
        private final String reason;
        private final long timestamp;

        public ReportEntry(String reporter, String reason, long timestamp) {
            this.reporter = reporter;
            this.reason = reason;
            this.timestamp = timestamp;
        }

        public String getReporter() {
            return reporter;
        }

        public String getReason() {
            return reason;
        }

        public long getTimestamp() {
            return timestamp;
        }
    }

    public static class ReportTarget {
        private final String targetName;
        private final List<ReportEntry> entries;

        public ReportTarget(String targetName, List<ReportEntry> entries) {
            this.targetName = targetName;
            this.entries = entries;
        }

        public String getTargetName() {
            return targetName;
        }

        public List<ReportEntry> getEntries() {
            return entries;
        }

        public int getCount() {
            return entries.size();
        }
    }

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
        List<ReportEntry> list = reportsByTarget.get(key);
        if (list == null) {
            list = Collections.synchronizedList(new ArrayList<>());
            reportsByTarget.put(key, list);
        }
        list.add(new ReportEntry(sender.getName(), reason, System.currentTimeMillis()));
        lastReportTime.put(sender.getUniqueId(), System.currentTimeMillis());

        int count = list.size();
        String msg = "§5§lMagmaAC §8| §fРепорт на §d" + targetName
                + " §8(§5" + count + "§8) §7от §f" + sender.getName()
                + "§8: §f" + reason;

        for (Player staff : Bukkit.getOnlinePlayers()) {
            if (staff.hasPermission("magmaac.reports.view") || staff.hasPermission("magmaac.admin")) {
                staff.sendMessage(msg);
            }
        }

        if (plugin.getConfig().getBoolean("settings.log-to-console", true)) {
            plugin.getLogger().info(msg.replaceAll("§[0-9a-fk-orx]", ""));
        }
    }

    public int getReportCount(String targetName) {
        List<ReportEntry> list = reportsByTarget.get(targetName.toLowerCase());
        return list == null ? 0 : list.size();
    }

    public List<ReportEntry> getReports(String targetName) {
        List<ReportEntry> list = reportsByTarget.get(targetName.toLowerCase());
        return list == null ? Collections.emptyList() : list;
    }

    public void clearReports(String targetName) {
        reportsByTarget.remove(targetName.toLowerCase());
    }

    public List<ReportTarget> getSortedTargets() {
        List<ReportTarget> result = new ArrayList<>();
        for (Map.Entry<String, List<ReportEntry>> entry : reportsByTarget.entrySet()) {
            List<ReportEntry> list = entry.getValue();
            if (list != null && !list.isEmpty()) {
                result.add(new ReportTarget(entry.getKey(), list));
            }
        }
        result.sort(new Comparator<ReportTarget>() {
            @Override
            public int compare(ReportTarget a, ReportTarget b) {
                return Integer.compare(b.getCount(), a.getCount());
            }
        });
        return result;
    }
}
