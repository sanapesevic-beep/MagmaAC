package su.magmaworld.ac.listener;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MovementListener implements Listener {

    private static final Pattern SPEED_BONUS_PATTERN = Pattern.compile("\\+?(\\d+)\\s*(?:скорост|speed)", Pattern.CASE_INSENSITIVE);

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

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        plugin.getProfileManager().onJoin(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChannelRegister(PlayerRegisterChannelEvent event) {
        String ch = event.getChannel();
        if ("minecraft:brand".equals(ch) || "MC|Brand".equals(ch)) {
            plugin.getProfileManager().onBrandRegister(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player attacker) {
            double dist = attacker.getLocation().distance(event.getEntity().getLocation());
            plugin.getProfileManager().recordHit(attacker, dist);
        }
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
        int maxEffectiveLevel = plugin.getConfig().getInt("checks.SpeedA.max-effective-speed-level", 10);
        double speedVExtraMargin = plugin.getConfig().getDouble("checks.SpeedA.speed-v-extra-margin", 0.12);
        double liquidBonus = plugin.getConfig().getDouble("checks.SpeedA.liquid-bonus", 0.25);

        int potionLevel = 0;
        PotionEffect speedEffect = player.getPotionEffect(PotionEffectType.SPEED);
        if (speedEffect != null) {
            potionLevel = speedEffect.getAmplifier() + 1;
        }

        int talismanBonus = countSpeedTalismanBonus(player);
        int effectiveLevel = Math.min(maxEffectiveLevel, potionLevel + talismanBonus);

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
                    String.format("dist=%.3f lim=%.3f spd=%d tal=%d", dist, limit, potionLevel, talismanBonus));
        } else {
            checkManager.decay(player, "SpeedA", decay);
        }
    }

    private int countSpeedTalismanBonus(Player player) {
        int totalBonus = 0;
        ItemStack offHand = player.getInventory().getItemInOffHand();
        int offHandBonus = parseTalismanSpeedBonus(offHand);
        if (offHandBonus > 0) {
            totalBonus += offHandBonus;
        }

        for (ItemStack item : player.getInventory().getContents()) {
            if (item == null || item == offHand || item.getType().isAir()) {
                continue;
            }
            int bonus = parseTalismanSpeedBonus(item);
            if (bonus > 0 && isActiveSlotTalisman(item)) {
                totalBonus += bonus;
            }
        }
        return totalBonus;
    }

    private boolean isActiveSlotTalisman(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return false;
        }
        String name = meta.hasDisplayName() ? stripColors(meta.getDisplayName()).toLowerCase(Locale.ROOT) : "";
        return name.contains("талисман") && !name.contains("левой руке");
    }

    private int parseTalismanSpeedBonus(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return 0;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return 0;
        }
        String name = meta.hasDisplayName() ? stripColors(meta.getDisplayName()).toLowerCase(Locale.ROOT) : "";
        boolean isTalisman = name.contains("талисман") || name.contains("talisman");

        List<String> lore = meta.getLore();
        int maxParsed = 0;
        if (lore != null) {
            for (String line : lore) {
                String clean = stripColors(line);
                Matcher matcher = SPEED_BONUS_PATTERN.matcher(clean);
                if (matcher.find()) {
                    try {
                        int val = Integer.parseInt(matcher.group(1));
                        if (val > maxParsed) {
                            maxParsed = val;
                        }
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        if (maxParsed > 0) {
            return maxParsed;
        }
        if (isTalisman && (name.contains("скорост") || name.contains("speed"))) {
            return 1;
        }
        return 0;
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
        plugin.getProfileManager().onQuit(uuid);
    }
}
