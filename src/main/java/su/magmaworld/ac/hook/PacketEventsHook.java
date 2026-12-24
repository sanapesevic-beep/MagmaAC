package su.magmaworld.ac.hook;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import su.magmaworld.ac.MagmaACPlugin;
import su.magmaworld.ac.check.KillAuraA;
import su.magmaworld.ac.check.ReachA;
import su.magmaworld.ac.check.TimerA;
import su.magmaworld.ac.manager.CheckManager;

import java.lang.reflect.Method;

public class PacketEventsHook {

    private final MagmaACPlugin plugin;
    private final CheckManager checkManager;

    private Object reachCheck;
    private Object killAuraCheck;
    private Object timerCheck;
    private boolean enabled;

    public PacketEventsHook(MagmaACPlugin plugin, CheckManager checkManager) {
        this.plugin = plugin;
        this.checkManager = checkManager;
    }

    public boolean hook() {
        Plugin pe = Bukkit.getPluginManager().getPlugin("packetevents");
        if (pe == null || !pe.isEnabled()) {
            plugin.getLogger().warning("PacketEvents не найден — пакетные проверки отключены.");
            this.enabled = false;
            return false;
        }

        try {
            Class<?> apiClass = Class.forName("com.github.retrooper.packetevents.PacketEvents");
            Object api = apiClass.getMethod("getAPI").invoke(null);
            Object eventManager = api.getClass().getMethod("getEventManager").invoke(api);

            Class<?> priorityClass = Class.forName("com.github.retrooper.packetevents.event.PacketListenerPriority");
            @SuppressWarnings({"unchecked", "rawtypes"})
            Object normalPriority = Enum.valueOf((Class<Enum>) priorityClass.asSubclass(Enum.class), "NORMAL");

            this.reachCheck = new ReachA(checkManager);
            this.killAuraCheck = new KillAuraA(checkManager);
            this.timerCheck = new TimerA(checkManager);

            Method register = findRegisterMethod(eventManager.getClass(), priorityClass);
            if (register == null) {
                plugin.getLogger().warning("Не найден registerListener в PacketEvents.");
                this.enabled = false;
                return false;
            }

            register.invoke(eventManager, reachCheck, normalPriority);
            register.invoke(eventManager, killAuraCheck, normalPriority);
            register.invoke(eventManager, timerCheck, normalPriority);

            this.enabled = true;
            plugin.getLogger().info("PacketEvents подключен: активны ReachA, KillAuraA, TimerA.");
            return true;
        } catch (Throwable t) {
            plugin.getLogger().warning("Ошибка подключения PacketEvents: " + t.getMessage());
            this.enabled = false;
            return false;
        }
    }

    private Method findRegisterMethod(Class<?> clazz, Class<?> priorityClass) {
        for (Method m : clazz.getMethods()) {
            if (m.getName().equals("registerListener") && m.getParameterCount() == 2) {
                Class<?>[] params = m.getParameterTypes();
                if (params[1].isAssignableFrom(priorityClass) || params[1] == priorityClass) {
                    return m;
                }
            }
        }
        return null;
    }

    public void unhook() {
        if (!enabled) {
            return;
        }
        try {
            Class<?> apiClass = Class.forName("com.github.retrooper.packetevents.PacketEvents");
            Object api = apiClass.getMethod("getAPI").invoke(null);
            Object eventManager = api.getClass().getMethod("getEventManager").invoke(api);

            for (Method m : eventManager.getClass().getMethods()) {
                if (m.getName().equals("unregisterListener") && m.getParameterCount() == 1) {
                    if (reachCheck != null) m.invoke(eventManager, reachCheck);
                    if (killAuraCheck != null) m.invoke(eventManager, killAuraCheck);
                    if (timerCheck != null) m.invoke(eventManager, timerCheck);
                    break;
                }
            }
        } catch (Throwable ignored) {
        } finally {
            this.enabled = false;
        }
    }

    public boolean isEnabled() {
        return enabled;
    }
}
