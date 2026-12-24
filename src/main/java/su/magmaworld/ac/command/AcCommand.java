package su.magmaworld.ac.command;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import su.magmaworld.ac.MagmaACPlugin;
import su.magmaworld.ac.data.DataManager;
import su.magmaworld.ac.manager.AlertManager;
import su.magmaworld.ac.manager.CheckManager;
import su.magmaworld.ac.manager.ProfileManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class AcCommand implements CommandExecutor, TabCompleter {

    private final MagmaACPlugin plugin;
    private final DataManager dataManager;
    private final AlertManager alertManager;

    public AcCommand(MagmaACPlugin plugin, DataManager dataManager, AlertManager alertManager) {
        this.plugin = plugin;
        this.dataManager = dataManager;
        this.alertManager = alertManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String prefix = plugin.getConfig().getString("settings.prefix", "§5§lMagmaAC §8| ");

        if (args.length == 0) {
            sender.sendMessage(prefix + "§7/ac mode <learning|live> §8- §fобучение или боевой режим");
            sender.sendMessage(prefix + "§7/ac detect <legit|cheat> <ник|all> [сек] §8- §fзапись базы PvP");
            sender.sendMessage(prefix + "§7/ac profile <ник> §8- §fпамять и клиент игрока");
            sender.sendMessage(prefix + "§7/ac trust <ник> §8- §fснять метку чита");
            sender.sendMessage(prefix + "§7/ac alerts §8- §fвкл/выкл логи");
            sender.sendMessage(prefix + "§7/ac status <игрок> §8- §fVL игрока");
            sender.sendMessage(prefix + "§7/ac clear <игрок> §8- §fсбросить VL");
            sender.sendMessage(prefix + "§7/ac reload §8- §fперезагрузить конфиг");
            sender.sendMessage(prefix + "§7/ac toggle §8- §fвкл/выкл плагин");
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "mode" -> {
                if (!sender.hasPermission("magmaac.admin")) {
                    sender.sendMessage(prefix + "§cНет прав.");
                    return true;
                }
                if (args.length < 2) {
                    CheckManager.EngineMode cur = plugin.getCheckManager().getEngineMode();
                    int legit = plugin.getProfileManager().getLegitHitsTotal();
                    int cheat = plugin.getProfileManager().getCheatHitsTotal();
                    sender.sendMessage(prefix + "§fРежим: §d" + cur.name() + " §8| §fБаза: §alegit=" + legit + " §c互斥/cheat=" + cheat);
                    return true;
                }
                CheckManager.EngineMode targetMode = switch (args[1].toLowerCase()) {
                    case "learning", "learn", "train" -> CheckManager.EngineMode.LEARNING;
                    case "live", "combat", "active" -> CheckManager.EngineMode.LIVE;
                    default -> null;
                };
                if (targetMode == null) {
                    sender.sendMessage(prefix + "§cУкажи §flearning §cили §flive§c.");
                    return true;
                }
                plugin.getCheckManager().setEngineMode(targetMode);
                sender.sendMessage(prefix + (targetMode == CheckManager.EngineMode.LIVE
                        ? "§aБоевой режим LIVE включен — античит детектит."
                        : "§eРежим LEARNING включен — античит молчит и копит базу."));
            }
            case "toggle" -> {
                if (!sender.hasPermission("magmaac.admin")) {
                    sender.sendMessage(prefix + "§cНет прав.");
                    return true;
                }
                boolean next = !plugin.getCheckManager().isEnabled();
                plugin.getCheckManager().setEnabled(next);
                String statusMsg = prefix + (next ? "§aАнтичит включен." : "§cАнтичит выключен.");
                Bukkit.getOnlinePlayers().stream()
                        .filter(p -> p.hasPermission("magmaac.alerts") || p.hasPermission("magmaac.admin"))
                        .forEach(p -> p.sendMessage(statusMsg));
                plugin.getLogger().info(statusMsg.replaceAll("§[0-9a-fk-orx]", ""));
            }
            case "reload" -> {
                if (!sender.hasPermission("magmaac.admin")) {
                    sender.sendMessage(prefix + "§cНет прав.");
                    return true;
                }
                plugin.reloadConfig();
                plugin.getProfileManager().load();
                sender.sendMessage(prefix + "§aКонфиг и профили MagmaAC перезагружены.");
            }
            case "alerts" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(prefix + "§7Команда только для игроков.");
                    return true;
                }
                if (!player.hasPermission("magmaac.alerts")) {
                    player.sendMessage(prefix + "§cНет прав.");
                    return true;
                }
                boolean enabled = alertManager.toggleAlerts(player);
                player.sendMessage(prefix + (enabled ? "§aЛоги нарушений включены." : "§7Логи нарушений выключены."));
            }
            case "status" -> {
                if (!sender.hasPermission("magmaac.admin")) {
                    sender.sendMessage(prefix + "§cНет прав.");
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(prefix + "§cУкажи игрока.");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    sender.sendMessage(prefix + "§cИгрок не в сети.");
                    return true;
                }
                Map<String, Double> vl = plugin.getCheckManager().getViolations(target.getUniqueId());
                sender.sendMessage(prefix + "§fVL игрока §d" + target.getName() + " §8(ping: §f" + target.getPing() + "ms§8):");
                if (vl.isEmpty()) {
                    sender.sendMessage("§8- §7Нарушений нет");
                } else {
                    vl.forEach((check, val) -> sender.sendMessage("§8- §f" + check + "§7: §d" + String.format("%.1f", val)));
                }
            }
            case "clear" -> {
                if (!sender.hasPermission("magmaac.admin")) {
                    sender.sendMessage(prefix + "§cНет прав.");
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(prefix + "§cУкажи игрока.");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    sender.sendMessage(prefix + "§cИгрок не в сети.");
                    return true;
                }
                plugin.getCheckManager().clearViolations(target.getUniqueId());
                sender.sendMessage(prefix + "§aVL сброшен для §f" + target.getName());
            }
            case "detect", "record" -> {
                if (!sender.hasPermission("magmaac.admin")) {
                    sender.sendMessage(prefix + "§cНет прав.");
                    return true;
                }
                if (args.length < 3) {
                    sender.sendMessage(prefix + "§cИспользование: §d/ac detect <legit|cheat> <ник|all> [сек]");
                    return true;
                }
                ProfileManager.DetectionMode mode = switch (args[1].toLowerCase()) {
                    case "legit", "эталон" -> ProfileManager.DetectionMode.LEGIT;
                    case "cheat", "soft", "софт" -> ProfileManager.DetectionMode.CHEAT;
                    default -> null;
                };
                if (mode == null) {
                    sender.sendMessage(prefix + "§cРежим должен быть §flegit §cили §fcheat§c.");
                    return true;
                }
                int sec = 0;
                if (args.length >= 4) {
                    try {
                        sec = Math.max(0, Integer.parseInt(args[3]));
                    } catch (NumberFormatException ignored) {
                    }
                }
                String modeLabel = mode == ProfileManager.DetectionMode.LEGIT ? "§aЭТАЛОН (LEGIT)" : "§cСОФТЫ (CHEAT)";
                if (args[2].equalsIgnoreCase("all")) {
                    ProfileManager.DetectionMode res = plugin.getProfileManager().toggleGlobalMode(mode, sec);
                    sender.sendMessage(prefix + (res == ProfileManager.DetectionMode.OFF
                            ? "§7Глобальная запись PvP выключена."
                            : "§fГлобальная запись: " + modeLabel));
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[2]);
                if (target == null) {
                    sender.sendMessage(prefix + "§cИгрок не в сети.");
                    return true;
                }
                ProfileManager.DetectionMode res = plugin.getProfileManager().togglePlayerMode(target.getUniqueId(), mode, sec);
                sender.sendMessage(prefix + (res == ProfileManager.DetectionMode.OFF
                        ? "§7Запись для §f" + target.getName() + " §7выключена."
                        : "§fЗапись для §d" + target.getName() + "§f: " + modeLabel));
            }
            case "profile" -> {
                if (!sender.hasPermission("magmaac.admin")) {
                    sender.sendMessage(prefix + "§cНет прав.");
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(prefix + "§cУкажи игрока.");
                    return true;
                }
                ProfileManager.PlayerProfile p = plugin.getProfileManager().findByName(args[1]);
                if (p == null) {
                    sender.sendMessage(prefix + "§cПрофиль не найден.");
                    return true;
                }
                sender.sendMessage(prefix + "§fПрофиль §d" + p.lastName + "§8:");
                sender.sendMessage("§8- §7Клиент: §f" + p.clientBrand + (p.flaggedClient ? " §c(подозрительный)" : " §a(обычный)"));
                sender.sendMessage("§8- §7Метка записи: §f" + p.sampleTag);
                sender.sendMessage("§8- §7Ударов записано: §f" + p.hits + " §8(avg §f" + String.format("%.2f", p.avgReach) + "§8, max §f" + String.format("%.2f", p.maxReach) + "§8)");
                sender.sendMessage("§8- §7Флагов всего: §d" + p.flagsTotal + " §8| §7Заходов: §f" + p.sessionCount);
            }
            case "trust" -> {
                if (!sender.hasPermission("magmaac.admin")) {
                    sender.sendMessage(prefix + "§cНет прав.");
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(prefix + "§cУкажи игрока.");
                    return true;
                }
                Player online = Bukkit.getPlayerExact(args[1]);
                ProfileManager.PlayerProfile existing = plugin.getProfileManager().findByName(args[1]);
                if (online != null) {
                    plugin.getProfileManager().setTrusted(online.getUniqueId(), online.getName(), true);
                } else if (existing != null) {
                    existing.trusted = true;
                    existing.flaggedClient = false;
                    plugin.getProfileManager().save();
                } else {
                    sender.sendMessage(prefix + "§cИгрок не найден в памяти.");
                    return true;
                }
                sender.sendMessage(prefix + "§aМетка подозрительного клиента снята для §f" + args[1]);
            }
            default -> sender.sendMessage(prefix + "§cНеизвестная подкоманда.");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("mode", "detect", "profile", "trust", "alerts", "status", "clear", "reload", "toggle");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("mode")) {
            return List.of("learning", "live");
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("detect") || args[0].equalsIgnoreCase("record"))) {
            return List.of("legit", "cheat");
        }
        if (args.length == 3 && (args[0].equalsIgnoreCase("detect") || args[0].equalsIgnoreCase("record"))) {
            List<String> names = new ArrayList<>();
            names.add("all");
            Bukkit.getOnlinePlayers().forEach(p -> names.add(p.getName()));
            return names;
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("status") || args[0].equalsIgnoreCase("clear")
                || args[0].equalsIgnoreCase("profile") || args[0].equalsIgnoreCase("trust"))) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
        }
        return List.of();
    }
}
