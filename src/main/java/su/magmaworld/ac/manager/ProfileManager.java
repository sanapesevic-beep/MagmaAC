package su.magmaworld.ac.manager;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import su.magmaworld.ac.MagmaACPlugin;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class ProfileManager {

    public enum DetectionMode {
        OFF,
        LEGIT,
        CHEAT
    }

    public static class PlayerProfile {
        public String lastName;
        public String clientBrand = "unknown";
        public String sampleTag = "none"; // legit | cheat | none
        public int hits;
        public double avgReach;
        public double maxReach;
        public int flagsTotal;
        public int sessionCount;
        public boolean flaggedClient;
        public boolean trusted;
        public long lastSeen;
    }

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final MagmaACPlugin plugin;
    private final File file;
    private final YamlConfiguration yaml;
    private final File recordingsDir;
    private final File samplesLog;

    private final Map<UUID, PlayerProfile> profiles = new ConcurrentHashMap<>();
    private final Map<UUID, DetectionMode> playerModes = new ConcurrentHashMap<>();
    private final Map<UUID, Long> playerModeUntil = new ConcurrentHashMap<>();
    private final Set<UUID> joinAnnounced = ConcurrentHashMap.newKeySet();

    private volatile DetectionMode globalMode = DetectionMode.OFF;
    private volatile long globalModeUntil = 0L;
    private volatile int legitHitsTotal = 0;
    private volatile int cheatHitsTotal = 0;

    public ProfileManager(MagmaACPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "profiles.yml");
        this.yaml = YamlConfiguration.loadConfiguration(file);
        this.recordingsDir = new File(plugin.getDataFolder(), "recordings");
        if (!recordingsDir.exists()) {
            recordingsDir.mkdirs();
        }
        this.samplesLog = new File(recordingsDir, "pvp_samples.log");
        load();
    }

    public int getLegitHitsTotal() {
        return legitHitsTotal;
    }

    public int getCheatHitsTotal() {
        return cheatHitsTotal;
    }

    public void load() {
        profiles.clear();
        legitHitsTotal = yaml.getInt("totals.legit-hits", 0);
        cheatHitsTotal = yaml.getInt("totals.cheat-hits", 0);

        ConfigurationSection root = yaml.getConfigurationSection("players");
        if (root == null) {
            return;
        }
        for (String key : root.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                ConfigurationSection sec = root.getConfigurationSection(key);
                if (sec == null) continue;
                PlayerProfile p = new PlayerProfile();
                p.lastName = sec.getString("name", key);
                p.clientBrand = sec.getString("brand", "unknown");
                p.sampleTag = sec.getString("sample-tag", "none");
                p.hits = sec.getInt("hits", 0);
                p.avgReach = sec.getDouble("avg-reach", 0.0);
                p.maxReach = sec.getDouble("max-reach", 0.0);
                p.flagsTotal = sec.getInt("flags", 0);
                p.sessionCount = sec.getInt("sessions", 0);
                p.flaggedClient = sec.getBoolean("flagged-client", false);
                p.trusted = sec.getBoolean("trusted", false);
                p.lastSeen = sec.getLong("last-seen", 0L);
                profiles.put(uuid, p);
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    public void save() {
        yaml.set("totals.legit-hits", legitHitsTotal);
        yaml.set("totals.cheat-hits", cheatHitsTotal);
        yaml.set("players", null);
        for (Map.Entry<UUID, PlayerProfile> entry : profiles.entrySet()) {
            String path = "players." + entry.getKey();
            PlayerProfile p = entry.getValue();
            yaml.set(path + ".name", p.lastName);
            yaml.set(path + ".brand", p.clientBrand);
            yaml.set(path + ".sample-tag", p.sampleTag);
            yaml.set(path + ".hits", p.hits);
            yaml.set(path + ".avg-reach", p.avgReach);
            yaml.set(path + ".max-reach", p.maxReach);
            yaml.set(path + ".flags", p.flagsTotal);
            yaml.set(path + ".sessions", p.sessionCount);
            yaml.set(path + ".flagged-client", p.flaggedClient);
            yaml.set(path + ".trusted", p.trusted);
            yaml.set(path + ".last-seen", p.lastSeen);
        }
        try {
            yaml.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Не удалось сохранить profiles.yml: " + e.getMessage());
        }
    }

    public PlayerProfile getOrCreate(UUID uuid, String name) {
        PlayerProfile p = profiles.computeIfAbsent(uuid, k -> new PlayerProfile());
        if (name != null && !name.isBlank()) {
            p.lastName = name;
        }
        p.lastSeen = System.currentTimeMillis();
        return p;
    }

    public PlayerProfile findByName(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        for (PlayerProfile p : profiles.values()) {
            if (p.lastName != null && p.lastName.toLowerCase(Locale.ROOT).equals(lower)) {
                return p;
            }
        }
        return null;
    }

    public void onJoin(Player player) {
        PlayerProfile p = getOrCreate(player.getUniqueId(), player.getName());
        p.sessionCount++;
        String brand = player.getClientBrandName();
        if (brand != null && !brand.isBlank()) {
            p.clientBrand = brand;
            if (isSuspiciousBrand(brand) && !p.trusted) {
                p.flaggedClient = true;
            }
        }
        announceClientIfReady(player, p);
    }

    public void onBrandRegister(Player player) {
        PlayerProfile p = getOrCreate(player.getUniqueId(), player.getName());
        String brand = player.getClientBrandName();
        if (brand != null && !brand.isBlank()) {
            p.clientBrand = brand;
            if (isSuspiciousBrand(brand) && !p.trusted) {
                p.flaggedClient = true;
            }
            announceClientIfReady(player, p);
        }
    }

    private void announceClientIfReady(Player player, PlayerProfile p) {
        if (!joinAnnounced.add(player.getUniqueId())) {
            return;
        }
        String prefix = plugin.getConfig().getString("settings.prefix", "§5§lMagmaAC §8| ");
        String tag = p.flaggedClient
                ? "§c[СОФТ/ПОДОЗР]"
                : ("legit".equals(p.sampleTag) ? "§a[ЭТАЛОН]" : "§7[БАЗА]");

        String msg = prefix + "§f" + player.getName() + " §7зашёл с клиента §d" + p.clientBrand + " " + tag;
        Bukkit.getOnlinePlayers().stream()
                .filter(staff -> staff.hasPermission("magmaac.alerts") || staff.hasPermission("magmaac.admin"))
                .forEach(staff -> staff.sendMessage(msg));

        if (plugin.getConfig().getBoolean("settings.log-to-console", true)) {
            plugin.getLogger().info(msg.replaceAll("§[0-9a-fk-orx]", ""));
        }
    }

    public void onQuit(UUID uuid) {
        joinAnnounced.remove(uuid);
        save();
    }

    public boolean isSuspiciousBrand(String brand) {
        String b = brand.toLowerCase(Locale.ROOT);
        return b.contains("meteor") || b.contains("wurst") || b.contains("aristois")
                || b.contains("impact") || b.contains("rusher") || b.contains("doomsday")
                || b.contains("thunder") || b.contains("future") || b.contains("vape")
                || b.contains("liquid") || b.contains("grim") || b.contains("cheat");
    }

    public void recordHit(Player attacker, double distance) {
        DetectionMode mode = getActiveMode(attacker.getUniqueId());
        if (mode == DetectionMode.OFF) {
            return;
        }
        PlayerProfile p = getOrCreate(attacker.getUniqueId(), attacker.getName());
        p.avgReach = (p.avgReach * p.hits + distance) / (p.hits + 1);
        p.hits++;
        if (distance > p.maxReach) {
            p.maxReach = distance;
        }

        if (mode == DetectionMode.LEGIT) {
            p.sampleTag = "legit";
            legitHitsTotal++;
        } else if (mode == DetectionMode.CHEAT) {
            p.sampleTag = "cheat";
            cheatHitsTotal++;
            if (!p.trusted) {
                p.flaggedClient = true;
            }
        }

        appendSampleLine(mode, attacker.getName(), p.clientBrand,
                String.format("HIT dist=%.3f avg=%.3f max=%.3f ping=%d", distance, p.avgReach, p.maxReach, attacker.getPing()));
    }

    public void recordFlag(Player player, String checkName, double vl) {
        PlayerProfile p = getOrCreate(player.getUniqueId(), player.getName());
        p.flagsTotal++;
        DetectionMode mode = getActiveMode(player.getUniqueId());
        if (mode == DetectionMode.CHEAT || (vl >= 15.0 && !p.trusted)) {
            p.flaggedClient = true;
            if (mode == DetectionMode.CHEAT) {
                p.sampleTag = "cheat";
            }
        }
        if (mode != DetectionMode.OFF) {
            appendSampleLine(mode, player.getName(), p.clientBrand,
                    String.format("FLAG check=%s vl=%.1f ping=%d", checkName, vl, player.getPing()));
        }
    }

    public void setTrusted(UUID uuid, String name, boolean trusted) {
        PlayerProfile p = getOrCreate(uuid, name);
        p.trusted = trusted;
        if (trusted) {
            p.flaggedClient = false;
        }
        save();
    }

    public DetectionMode togglePlayerMode(UUID uuid, DetectionMode mode, int seconds) {
        DetectionMode current = getActiveMode(uuid);
        if (current == mode) {
            playerModes.remove(uuid);
            playerModeUntil.remove(uuid);
            return DetectionMode.OFF;
        }
        playerModes.put(uuid, mode);
        if (seconds > 0) {
            playerModeUntil.put(uuid, System.currentTimeMillis() + seconds * 1000L);
        } else {
            playerModeUntil.remove(uuid);
        }
        return mode;
    }

    public DetectionMode toggleGlobalMode(DetectionMode mode, int seconds) {
        refreshGlobalMode();
        if (globalMode == mode) {
            globalMode = DetectionMode.OFF;
            globalModeUntil = 0L;
            return DetectionMode.OFF;
        }
        globalMode = mode;
        globalModeUntil = seconds > 0 ? System.currentTimeMillis() + seconds * 1000L : 0L;
        return mode;
    }

    public DetectionMode getActiveMode(UUID uuid) {
        refreshGlobalMode();
        Long until = playerModeUntil.get(uuid);
        if (until != null && System.currentTimeMillis() > until) {
            playerModes.remove(uuid);
            playerModeUntil.remove(uuid);
        }
        DetectionMode personal = playerModes.get(uuid);
        if (personal != null) {
            return personal;
        }
        return globalMode;
    }

    private void refreshGlobalMode() {
        if (globalMode != DetectionMode.OFF && globalModeUntil > 0 && System.currentTimeMillis() > globalModeUntil) {
            globalMode = DetectionMode.OFF;
            globalModeUntil = 0L;
        }
    }

    private void appendSampleLine(DetectionMode mode, String name, String brand, String payload) {
        String line = String.format("[%s] [%s] %s (%s) %s",
                LocalDateTime.now().format(TS_FMT), mode.name(), name, brand, payload);
        try (PrintWriter out = new PrintWriter(new FileWriter(samplesLog, true))) {
            out.println(line);
        } catch (IOException ignored) {
        }
    }
}
