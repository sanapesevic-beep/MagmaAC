package su.magmaworld.ac.check;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import su.magmaworld.ac.data.PlayerData;
import su.magmaworld.ac.manager.CheckManager;

public class FlyA {

    private final CheckManager checkManager;

    public FlyA(CheckManager checkManager) {
        this.checkManager = checkManager;
    }

    public void check(Player player, PlayerData data, double deltaY) {
        if (data.isExemptFromMovement()) {
            data.resetAirTicks();
            return;
        }

        if (player.isOnGround() || hasSupportNearby(player)) {
            data.resetAirTicks();
            checkManager.decay(player, "FlyA", 0.05);
            return;
        }

        int airTicks = data.getAirTicks();

        // Затяжное зависание в воздухе без падения (актуально для анархии и перлов)
        if (airTicks > 24 && Math.abs(deltaY) < 0.04) {
            checkManager.flag(player, "FlyA", 2.0,
                    String.format("air=%d dY=%.3f", airTicks, deltaY));
        } else if (airTicks > 45 && deltaY >= -0.02) {
            checkManager.flag(player, "FlyA", 2.5,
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
