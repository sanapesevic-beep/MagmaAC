package su.magmaworld.ac.check;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import su.magmaworld.ac.data.DataManager;
import su.magmaworld.ac.data.PlayerData;
import su.magmaworld.ac.manager.CheckManager;

public class NoSlowA implements Listener {

    private final DataManager dataManager;
    private final CheckManager checkManager;

    public NoSlowA(DataManager dataManager, CheckManager checkManager) {
        this.dataManager = dataManager;
        this.checkManager = checkManager;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (event.getTo() == null) {
            return;
        }

        PlayerData data = dataManager.getOrCreate(player);
        if (data.isExemptFromMovement()) {
            return;
        }

        boolean usingItem = player.isHandRaised() || player.isBlocking();
        if (!usingItem || !player.isSprinting()) {
            return;
        }

        double dist = Math.hypot(
                event.getTo().getX() - event.getFrom().getX(),
                event.getTo().getZ() - event.getFrom().getZ()
        );

        Material feet = event.getTo().getBlock().getType();
        if (feet == Material.WATER || feet == Material.LAVA || feet == Material.ICE || feet == Material.PACKED_ICE || feet == Material.BLUE_ICE) {
            return;
        }

        // При использовании еды, лука или щита спринт-скорость заметно ниже обычной
        if (dist > 0.24) {
            checkManager.flag(player, "NoSlowA", 1.5,
                    String.format("dist=%.3f item=%s", dist, player.getActiveItem().getType().name()));
        } else {
            checkManager.decay(player, "NoSlowA", 0.05);
        }
    }
}
