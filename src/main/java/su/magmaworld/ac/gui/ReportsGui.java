package su.magmaworld.ac.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import su.magmaworld.ac.MagmaACPlugin;
import su.magmaworld.ac.manager.ReportManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ReportsGui implements Listener {

    private static final String TITLE_PREFIX = "§5MagmaWorld §8| §fРепорты";
    private static final int PAGE_SIZE = 45;

    private final MagmaACPlugin plugin;
    private final ReportManager reportManager;

    public ReportsGui(MagmaACPlugin plugin, ReportManager reportManager) {
        this.plugin = plugin;
        this.reportManager = reportManager;
    }

    public void open(Player staff, int page) {
        List>> entries = reportManager.getSortedTargets();
        int maxPage = Math.max(0, (entries.size() - 1) / PAGE_SIZE);
        int safePage = Math.max(0, Math.min(page, maxPage));

        Inventory inv = Bukkit.createInventory(null, 54, TITLE_PREFIX + " §8(" + (safePage + 1) + "/" + (maxPage + 1) + ")");

        int start = safePage * PAGE_SIZE;
        int end = Math.min(entries.size(), start + PAGE_SIZE);

        for (int i = start; i < end; i++) {
            Map.Entry<String, List<ReportManager.ReportEntry>> entry = entries.get(i);
            String targetName = entry.getKey();
            List<ReportManager.ReportEntry> list = entry.getValue();
            int count = list.size();

            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta) head.getItemMeta();
            if (meta != null) {
                OfflinePlayer offline = Bukkit.getOfflinePlayer(targetName);
                meta.setOwningPlayer(offline);
                String display = offline.getName() != null ? offline.getName() : targetName;
                meta.setDisplayName("§d" + display + " §8— §5" + count + " " + pluralReports(count));

                List<String> lore = new ArrayList<>();
                Player online = Bukkit.getPlayerExact(display);
                lore.add("§7Статус: " + (online != null ? "§aОнлайн §8(ping: §f" + online.getPing() + "ms§8)" : "§7Офлайн"));
                lore.add("§7Всего репортов: §d" + count);
                lore.add("");
                lore.add("§7Последние причины:");
                int fromIdx = Math.max(0, list.size() - 3);
                for (int j = list.size() - 1; j >= fromIdx; j--) {
                    ReportManager.ReportEntry r = list.get(j);
                    lore.add("§8• §f" + r.reporter() + "§7: " + r.reason());
                }
                lore.add("");
                lore.add("§aЛКМ §8— §fтелепорт к игроку");
                lore.add("§cПКМ §8— §fочистить репорты");
                meta.setLore(lore);
                head.setItemMeta(meta);
            }
            inv.setItem(i - start, head);
        }

        ItemStack glass = namedItem(Material.PURPLE_STAINED_GLASS_PANE, " ");
        for (int slot = 45; slot < 54; slot++) {
            inv.setItem(slot, glass);
        }

        if (safePage > 0) {
            inv.setItem(45, namedItem(Material.ARROW, "§dНазад"));
        }
        inv.setItem(49, namedItem(Material.BOOK, "§fВсего целей: §d" + entries.size()));
        if (safePage < maxPage) {
            inv.setItem(53, namedItem(Material.ARROW, "§dДалее"));
        }

        staff.openInventory(inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player staff)) {
            return;
        }
        String title = event.getView().getTitle();
        if (!title.startsWith(TITLE_PREFIX)) {
            return;
        }
        event.setCancelled(true);

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType().isAir()) {
            return;
        }

        int currentPage = parsePage(title);
        int slot = event.getRawSlot();

        if (slot == 45 && clicked.getType() == Material.ARROW) {
            open(staff, currentPage - 1);
            return;
        }
        if (slot == 53 && clicked.getType() == Material.ARROW) {
            open(staff, currentPage + 1);
            return;
        }
        if (slot >= PAGE_SIZE) {
            return;
        }

        if (clicked.getType() == Material.PLAYER_HEAD && clicked.getItemMeta() instanceof SkullMeta meta) {
            OfflinePlayer owner = meta.getOwningPlayer();
            String targetName = owner != null && owner.getName() != null ? owner.getName() : "";
            if (targetName.isEmpty()) {
                return;
            }

            String prefix = plugin.getConfig().getString("settings.prefix", "§5§lMagmaAC §8| ");

            if (event.getClick() == ClickType.RIGHT || event.getClick() == ClickType.SHIFT_RIGHT) {
                reportManager.clearReports(targetName);
                staff.sendMessage(prefix + "§aРепорты по игроку §f" + targetName + " §aочищены.");
                open(staff, currentPage);
                return;
            }

            Player target = Bukkit.getPlayerExact(targetName);
            if (target != null && target.isOnline()) {
                staff.closeInventory();
                staff.teleport(target.getLocation());
                staff.sendMessage(prefix + "§aТелепорт к §f" + target.getName() + "§a.");
            } else {
                staff.sendMessage(prefix + "§cИгрок §f" + targetName + " §cсейчас не в сети.");
            }
        }
    }

    private ItemStack namedItem(Material mat, String name) {
        ItemStack item = new ItemStack(mat);
        var meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            item.setItemMeta(meta);
        }
        return item;
    }

    private int parsePage(String title) {
        try {
            int idx = title.lastIndexOf('(');
            int slash = title.indexOf('/', idx);
            if (idx != -1 && slash != -1) {
                return Math.max(0, Integer.parseInt(title.substring(idx + 1, slash).trim()) - 1);
            }
        } catch (NumberFormatException ignored) {
        }
        return 0;
    }

    private String pluralReports(int n) {
        int mod100 = n % 100;
        if (mod100 >= 11 && mod100 <= 14) {
            return "репортов";
        }
        return switch (n % 10) {
            case 1 -> "репорт";
            case 2, 3, 4 -> "репорта";
            default -> "репортов";
        };
    }
}
