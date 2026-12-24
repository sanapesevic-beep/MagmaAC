package su.magmaworld.ac.hook;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListener;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import org.bukkit.Bukkit;
import su.magmaworld.ac.MagmaACPlugin;
import su.magmaworld.ac.check.KillAuraA;
import su.magmaworld.ac.check.ReachA;
import su.magmaworld.ac.check.TimerA;
import su.magmaworld.ac.manager.CheckManager;

import java.lang.reflect.Method;

public class PacketEventsHook {

    private final MagmaACPlugin plugin;
    private final CheckManager checkManager;

    private ReachA reachCheck;
    private KillAuraA killAuraCheck;
    private TimerA timerCheck;
    private PacketListener reachListener;
    private PacketListener killAuraListener;
    private PacketListener timerListener;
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

        this.reachListener = asPacketListener(reachCheck);
        this.killAuraListener = asPacketListener(killAuraCheck);
        this.timerListener = asPacketListener(timerCheck);

        register(eventManager, reachListener);
        register(eventManager, killAuraListener);
        register(eventManager, timerListener);

        this.enabled = true;
        plugin.getLogger().info("PacketEvents подключен: активны ReachA, KillAuraA, TimerA.");
        return true;
    }

    private PacketListener asPacketListener(Object check) {
        if (check instanceof PacketListener listener) {
            return listener;
        }
        return new PacketListener() {};
    }

    private void register(Object eventManager, PacketListener listener) {
        if (listener == null) {
            return;
        }
        try {
            Method m = eventManager.getClass().getMethod("registerListener", PacketListener.class, PacketListenerPriority.class);
            m.invoke(eventManager, listener, PacketListenerPriority.NORMAL);
        } catch (Exception e) {
            plugin.getLogger().warning("Не удалось зарегистрировать PacketListener: " + e.getMessage());
        }
    }

    public void unhook() {
        if (!enabled) {
            return;
        }
        var eventManager = PacketEvents.getAPI().getEventManager();
        unregister(eventManager, reachListener);
        unregister(eventManager, killAuraListener);
        unregister(eventManager, timerListener);
        this.enabled = false;
    }

    private void unregister(Object eventManager, PacketListener listener) {
        if (listener == null) {
            return;
        }
        try {
            Method m = eventManager.getClass().getMethod("unregisterListener", PacketListener.class);
            m.invoke(eventManager, listener);
        } catch (Exception ignored) {
        }
    }

    public boolean isEnabled() {
        return enabled;
    }
}
