package su.magmaworld.ac.check;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.util.Vector;
import su.magmaworld.ac.MagmaACPlugin;
import su.magmaworld.ac.data.DataManager;
import su.magmaworld.ac.data.PlayerData;
import su.magmaworld.ac.manager.CheckManager;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class VelocityA implements Listener {

    private record PendingVelocity(Vector expected, long timestamp, boolean verticalOnly) {}

    private final MagmaACPlugin plugin;
    private final DataManager dataManager;
    private final CheckManager checkManager;
    private final Map<UUID, PendingVelocity> pending = new ConcurrentHashMap<>();

    public VelocityA(MagmaACPlugin plugin, DataManager dataManager, CheckManager checkManager) {
        this.plugin = plugin;
        this.dataManager = dataManager;
        this.checkManager = checkManager;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onVelocity(PlayerVelocityEvent event) {
        Player player = event.getPlayer();
        PlayerData data = dataManager.getOrCreate(player);
        data.markVelocity();

        Vector vel = event.getVelocity().clone();
        double expectedHorizontal = Math.hypot(vel.getX(), vel.getZ());
        double expectedY = vel.getY();

        if (expectedHorizontal < 0.08 && expectedY < 0.12) {
            return;
        }

        UUID uuid = player.getUniqueId();
        boolean verticalOnly = expectedHorizontal < 0.05;
        pending.put(uuid, new PendingVelocity(vel, System.currentTimeMillis(), verticalOnly));

        // Проверяем фактический отклик через ~180 мс (8-9 тиков), чтобы не ловить рассинхрон на пинге
        Bukkit.getScheduler().runTaskLater(plugin, () -> verify(player, uuid), 4L);
    }

    private void verify(Player player, UUID uuid) {
        PendingVelocity record = pending.remove(uuid);
        if (record == null || !player.isOnline()) {
            return;
        }

        if (System.currentTimeMillis() - record.timestamp() > 1500L) {
            return;
        }

        PlayerData data = dataManager.get(uuid);
        if (data == null || player.isFlying() || player.getAllowFlight() || player.isGliding() || player.isInsideVehicle()) {
            return;
        }

        Material feet = player.getLocation().getBlock().getType();
        if (feet == Material.WATER || feet == Material.LAVA || feet == Material.COBWEB || feet == Material.LADDER || feet == Material.VINE) {
            return;
        }

        Vector actual = player.getVelocity();
        double expectedH = Math.hypot(record.expected().getX(), record.expected().getZ());
        double actualH = Math.hypot(actual.getX(), actual.getZ());

        int ping = Math.max(0, player.getPing());
        double pingAllowance = Math.min(0.35, ping * 0.0012);

        if (!record.verticalOnly() && expectedH > 0.18) {
            double ratioH = actualH / expectedH;
            if (ratioH < (0.35 - pingAllowance)) {
                checkManager.flag(player, "VelocityA", 2.0,
                        String.format("h=%.2f/%.2f (%.0f%%)", actualH, expectedH, ratioH * 100.0));
                return;
            }
        }

        double expectedY = record.expected().getY();
        if (expectedY > 0.22) {
            double ratioY = actual.getY() / expectedY;
            if (ratioY < (0.30 - pingAllowance)) {
                checkManager.flag(player, "VelocityA", 1.5,
                        String.format("y=%.2f/%.2f (%.0f%%)", actual.getY(), expectedY, ratioY * 100.0));
                return;
            }
        }

        checkManager.decay(player, "VelocityA", 0.1);
    }
}
