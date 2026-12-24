package su.magmaworld.ac.hook;

import com.github.retrooper.packetevents.PacketEvents;
import org.bukkit.Bukkit;
import su.magmaworld.ac.MagmaACPlugin;

public class PacketEventsHook {

    private final MagmaACPlugin plugin;
    private boolean enabled;

    public PacketEventsHook(MagmaACPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean hook() {
        if (Bukkit.getPluginManager().getPlugin("packetevents") == null) {
            plugin.getLogger().warning("PacketEvents не найден — пакетные проверки (Reach/KillAura/Timer) отключены.");
            this.enabled = false;
            return false;
        }
        this.enabled = true;
        PacketEvents.getAPI().getEventManager();
        plugin.getLogger().info("PacketEvents подключен к MagmaAC.");
        return true;
    }

    public boolean isEnabled() {
        return enabled;
    }
}
