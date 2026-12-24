package su.magmaworld.ac.check;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import su.magmaworld.ac.MagmaACPlugin;
import su.magmaworld.ac.data.PlayerData;
import su.magmaworld.ac.manager.CheckManager;

public class FlyA {

    private final MagmaACPlugin plugin;
    private final CheckManager checkManager;

    public FlyA(MagmaACPlugin plugin, CheckManager checkManager) {
        this.plugin = plugin;
        this.checkManager = checkManager;
    }

    public void check(Player player, PlayerData data, double deltaY) {
        if (data.isExemptFromMovement()) {
            data.resetAirTicks();
            return;
        }

        double decay = plugin.getConfig().getDouble("checks.FlyA.decay", 0.05);

        if (player.isOnGround() || hasSupportNearby(player)) {
            data.resetAirTicks();
            checkManager.decay(player, "FlyA", decay);
            return;
        }

        int airTicks = data.getAirTicks();
        int hoverTicks = plugin.getConfig().getInt("checks.FlyA.hover-air-ticks", 24);
        double hoverMaxDy = plugin.getConfig().getDouble("checks.FlyA.hover-max-delta-y", 0.04);
        double hoverVl = plugin.getConfig().getDouble("checks.FlyA.hover-vl-add", 2.0);

        int floatTicks = plugin.getConfig().getInt("checks.FlyA.float-air-ticks", 45);
        double floatMinDy = plugin.getConfig().getDouble("checks.FlyA.float-min-delta-y", -0.02);
        double floatVl = plugin.getConfig().getDouble("checks.FlyA.float-vl-add", 2.5);

        if (airTicks > hoverTicks && Math.abs(deltaY) < hoverMaxDy) {
            checkManager.flag(player, "FlyA", hoverVl,
                    String.format("air=%d dY=%.3f", airTicks, deltaY));
        } else if (airTicks > floatTicks && deltaY >= floatMinDy) {
            checkManager.flag(player, "FlyA", floatVl,
                    String.format("hover air=%d dY=%.3f", airTicks, deltaY));
        }
    }

    private boolean hasSupportNearby(Player player) {
        var loc = player.getLocation();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                Material below = loc.clone().add(dx, -0.5, dz).getBlock().getType();
                Material at = loc.clone().add(dx, 0.0, dz).getBlock().getType();
                if (below == Material.WATER || below == Material.LAVA || below == Material.COBWEB
                        || below == Material.SCAFFOLDING || below == Material.LADDER || below == Material.VINE
                        || at == Material.WATER || at == Material.LAVA || at == Material.COBWEB) {
                    return true;
                }
            }
        }
        return false;
    }
}
