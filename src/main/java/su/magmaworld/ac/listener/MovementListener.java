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
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import su.magmaworld.ac.MagmaACPlugin;
import su.magmaworld.ac.check.FlyA;
import su.magmaworld.ac.check.VelocityA;
import su.magmaworld.ac.data.DataManager;
import su.magmaworld.ac.data.PlayerData;
import su.magmaworld.ac.manager.CheckManager;

import java.util.List;
import java.util.Locale;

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
        if (plugin.getConfig().getBoolean("checks.FlyA.enabled", true)) {
            flyCheck.check(player, data, deltaY);
        }

        if (data.isExemptFromMovement()) {
            return;
        }

        if (!plugin.getConfig().getBoolean("checks.SpeedA.enabled", true)) {
            return;
        }

        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        double dist = Math.hypot(dx, dz);

        double sprintLimit = plugin.getConfig().getDouble("checks.SpeedA.sprint-limit", 0.38);
        double walkLimit = plugin.getConfig().getDouble("checks.SpeedA.walk-limit", 0.30);
        double speedBonus = plugin.getConfig().getDouble("checks.SpeedA.speed-effect-bonus", 0.065);
        double talismanBonusPerItem = plugin.getConfig().getDouble("checks.SpeedA.talisman-speed-bonus", 0.08);
        int maxEffectiveLevel = plugin.getConfig().getInt("checks.SpeedA.max-effective-speed-level", 8);
        double speedVExtraMargin = plugin.getConfig().getDouble("checks.SpeedA.speed-v-extra-margin", 0.09);
        double liquidBonus = plugin.getConfig().getDouble("checks.SpeedA.liquid-bonus", 0.25);

        int potionLevel = 0;
        PotionEffect speedEffect = player.getPotionEffect(PotionEffectType.SPEED);
        if (speedEffect != null) {
            potionLevel = speedEffect.getAmplifier() + 1;
        }

        int talismanCount = countSpeedTalismans(player);
        int effectiveLevel = Math.min(maxEffectiveLevel, potionLevel + talismanCount);

        double limit = player.isSprinting() ? sprintLimit : walkLimit;
        limit += effectiveLevel * speedBonus;

        if (potionLevel >= 5) {
            limit += speedVExtraMargin;
        }

        Material feet = to.getBlock().getType();
        if (feet == Material.WATER || feet == Material.LAVA || feet == Material.COBWEB) {
            limit += liquidBonus;
        }

        double vlAdd = plugin.getConfig().getDouble("checks.SpeedA.vl-add", 1.5);
        double decay = plugin.getConfig().getDouble("checks.SpeedA.decay", 0.05);

        if (dist > limit) {
            checkManager.flag(player, "SpeedA", vlAdd,
                    String.format("dist=%.3f lim=%.3f spd=%d tal=%d", dist, limit, potionLevel, talismanCount));
        } else {
            checkManager.decay(player, "SpeedA", decay);
        }
    }

    private int countSpeedTalismans(Player player) {
        int found = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (isSpeedTalisman(item)) {
                found++;
            }
        }
        ItemStack offHand = player.getInventory().getItemInOffHand();
        if (isSpeedTalisman(offHand) && !containsSameReference(player, offHand)) {
            found++;
        }
        return found;
    }

    private boolean containsSameReference(Player player, ItemStack target) {
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (item == target) {
                return true;
            }
        }
        return false;
    }

    private boolean isSpeedTalisman(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return false;
        }
        String name = meta.hasDisplayName() ? stripColors(meta.getDisplayName()).toLowerCase(Locale.ROOT) : "";
        boolean nameMatches = name.contains("талисман") && (name.contains("скорост") || name.contains("speed"));

        List<String> lore = meta.getLore();
        boolean loreMatches = false;
        if (lore != null) {
            for (String line : lore) {
                String clean = stripColors(line).toLowerCase(Locale.ROOT);
                if (clean.contains("скорост") || clean.contains("speed")) {
                    loreMatches = true;
                    break;
                }
            }
        }
        return nameMatches || (name.contains("талисман") && loreMatches);
    }

    private String stripColors(String text) {
        return text.replaceAll("§[0-9a-fk-orx]|&[0-9a-fk-orx]", "");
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
