package su.magmaworld.ac.listener;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.potion.PotionEffectType;
import su.magmaworld.ac.MagmaACPlugin;
import su.magmaworld.ac.check.FlyA;
import su.magmaworld.ac.check.VelocityA;
import su.magmaworld.ac.data.DataManager;
import su.magmaworld.ac.data.PlayerData;
import su.magmaworld.ac.manager.CheckManager;

public class MovementListener implements Listener {

    private final MagmaACPlugin plugin;
    private final DataManager dataManager;
    private final CheckManager checkManager;
    private final FlyA flyCheck;
    private final VelocityA velocityCheck;

    public MovementListener(
            MagmaACPlugin plugin,
            DataManager dataManager,
            CheckManager checkManager,
            FlyA flyCheck,
            VelocityA velocityCheck
    ) {
        this.plugin = plugin;
        this.dataManager = dataManager;
        this.checkManager = checkManager;
        this.flyCheck = flyCheck;
        this.velocityCheck = velocityCheck;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) {
            return;
        }

        PlayerData data = dataManager.getOrCreate(player);
        data.setLastLocation(to.clone());

        if (player.isOnGround()) {
            data.setLastGroundLocation(to.clone());
            data.resetAirTicks();
        } else {
            data.incrementAirTicks();
        }

        double deltaY = to.getY() - from.getY();
        flyCheck.check(player, data, deltaY);

        if (data.isExemptFromMovement()) {
            return;
        }

        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        double dist = Math.hypot(dx, dz);

        double limit = player.isSprinting() ? 0.38 : 0.30;
        if (player.hasPotionEffect(PotionEffectType.SPEED)) {
            int amp = player.getPotionEffect(PotionEffectType.SPEED).getAmplifier() + 1;
            limit += amp * 0.065;
        }

        Material feet = to.getBlock().getType();
        if (feet == Material.WATER || feet == Material.LAVA || feet == Material.COBWEB) {
            limit += 0.25;
        }

        if (dist > limit) {
            checkManager.flag(player, "SpeedA", 1.5,
                    String.format("dist=%.3f lim=%.3f air=%d", dist, limit, data.getAirTicks()));
        } else {
            checkManager.decay(player, "SpeedA", 0.05);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        dataManager.getOrCreate(event.getPlayer()).markTeleport();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onVelocity(PlayerVelocityEvent event) {
        dataManager.getOrCreate(event.getPlayer()).markVelocity();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player) {
            dataManager.getOrCreate(player).markDamage();
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        var uuid = event.getPlayer().getUniqueId();
        velocityCheck.clear(uuid);
        dataManager.remove(uuid);
        checkManager.clearViolations(uuid);
    }
}
