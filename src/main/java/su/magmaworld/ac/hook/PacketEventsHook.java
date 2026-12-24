package su.magmaworld.ac.hook;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import org.bukkit.Bukkit;
import su.magmaworld.ac.MagmaACPlugin;
import su.magmaworld.ac.check.KillAuraA;
import su.magmaworld.ac.check.ReachA;
import su.magmaworld.ac.check.TimerA;
import su.magmaworld.ac.manager.CheckManager;

public class PacketEventsHook {

    private final MagmaACPlugin plugin;
    private final CheckManager checkManager;

    private ReachA reachCheck;
    private KillAuraA killAuraCheck;
    private TimerA timerCheck;
    private boolean enabled;

    public PacketEventsHook(MagmaACPlugin plugin, CheckManager checkManager) {
        this.plugin = plugin;
        this.checkManager = checkManager;
    }

    public boolean hook() {
        if (Bukkit.getPluginManager().getPlugin("packetevents") == null) {
            plugin.getLogger().warning("PacketEvents не найден — пакетные проверки (Reach/KillAura/Timer) отключены.");
            this.enabled = false;
            return false;
        }

        var eventManager = PacketEvents.getAPI().getEventManager();
        this.reachCheck = new ReachA(checkManager);
        this.killAuraCheck = new KillAuraA(checkManager);
        this.timerCheck = new TimerA(checkManager);

        eventManager.registerListener(reachCheck, PacketListenerPriority.NORMAL);
        eventManager.registerListener(killAuraCheck, PacketListenerPriority.NORMAL);
        eventManager.registerListener(timerCheck, PacketListenerPriority.NORMAL);

        this.enabled = true;
        plugin.getLogger().info("PacketEvents подключен: активны ReachA, KillAuraA, TimerA.");
        return true;
    }

    public void unhook() {
        if (!enabled) {
            return;
        }
        var eventManager = PacketEvents.getAPI().getEventManager();
        if (reachCheck != null) eventManager.unregisterListener(reachCheck);
        if (killAuraCheck != null) eventManager.unregisterListener(killAuraCheck);
        if (timerCheck != null) eventManager.unregisterListener(timerCheck);
        this.enabled = false;
    }

    public boolean isEnabled() {
        return enabled;
    }
}
