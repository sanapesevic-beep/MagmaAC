package su.magmaworld.ac.command;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import su.magmaworld.ac.MagmaACPlugin;
import su.magmaworld.ac.gui.ReportsGui;
import su.magmaworld.ac.manager.ReportManager;

import java.util.Arrays;
import java.util.List;

public class ReportCommand implements CommandExecutor, TabCompleter {

    private final MagmaACPlugin plugin;
    private final ReportManager reportManager;
    private final ReportsGui reportsGui;

    public ReportCommand(MagmaACPlugin plugin, ReportManager reportManager, ReportsGui reportsGui) {
        this.plugin = plugin;
        this.reportManager = reportManager;
        this.reportsGui = reportsGui;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String prefix = plugin.getConfig().getString("settings.prefix", "§5§lMagmaAC §8| ");

        if (command.getName().equalsIgnoreCase("reports")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(prefix + "§7Меню репортов доступно только в игре.");
                return true;
            }
            if (!player.hasPermission("magmaac.reports.view") && !player.hasPermission("magmaac.admin")) {
                player.sendMessage(prefix + "§cНет прав для просмотра репортов.");
                return true;
            }
            reportsGui.open(player, 0);
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage(prefix + "§7Команда только для игроков.");
            return true;
        }

        if (args.length < 2) {
            player.sendMessage(prefix + "§7Использование: §d/report <ник> <причина>");
            return true;
        }

        String targetName = args[0];
        if (targetName.equalsIgnoreCase(player.getName())) {
            player.sendMessage(prefix + "§cНельзя кинуть репорт на самого себя.");
            return true;
        }

        long cooldown = plugin.getConfig().getLong("reports.cooldown-seconds", 30L);
        if (!reportManager.canReport(player, cooldown)) {
            long left = reportManager.getRemainingCooldown(player, cooldown);
            player.sendMessage(prefix + "§cПодожди §f" + left + " сек. §cперед следующим репортом.");
            return true;
        }

        String reason = String.join(" ", Arrays.copyOfRange(args, 1, args.length)).trim();
        if (reason.length() > 80) {
            reason = reason.substring(0, 80);
        }

        reportManager.addReport(player, targetName, reason);
        player.sendMessage(prefix + "§aРепорт на §f" + targetName + " §aотправлен.");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("report") && args.length == 1) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
        }
        return List.of();
    }
}
