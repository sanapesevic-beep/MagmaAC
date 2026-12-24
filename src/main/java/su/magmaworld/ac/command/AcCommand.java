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
            sender.sendMessage(prefix + "§7/ac toggle §8- §fвкл/выкл античит");
            sender.sendMessage(prefix + "§7/ac reload §8- §fперезагрузить конфиг");
            sender.sendMessage(prefix + "§7/ac alerts §8- §fвкл/выкл логи");
            sender.sendMessage(prefix + "§7/ac status <игрок> §8- §fпроверки игрока");
            sender.sendMessage(prefix + "§7/ac clear <игрок> §8- §fсбросить VL");
            return true;
        }

        switch (args[0].toLowerCase()) {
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
                sender.sendMessage(prefix + "§aКонфиг MagmaAC перезагружен.");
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
            default -> sender.sendMessage(prefix + "§cНеизвестная подкоманда.");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("toggle", "reload", "alerts", "status", "clear");
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("status") || args[0].equalsIgnoreCase("clear"))) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
        }
        return List.of();
    }
}
