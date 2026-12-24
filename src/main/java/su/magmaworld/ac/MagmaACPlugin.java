package su.magmaworld.ac;

import org.bukkit.plugin.java.JavaPlugin;
import su.magmaworld.ac.check.FlyA;
import su.magmaworld.ac.check.NoSlowA;
import su.magmaworld.ac.check.VelocityA;
import su.magmaworld.ac.command.AcCommand;
import su.magmaworld.ac.data.DataManager;
import su.magmaworld.ac.hook.PacketEventsHook;
import su.magmaworld.ac.listener.MovementListener;
import su.magmaworld.ac.manager.AlertManager;
import su.magmaworld.ac.manager.CheckManager;

public class MagmaACPlugin extends JavaPlugin {

    private DataManager dataManager;
    private AlertManager alertManager;
    private CheckManager checkManager;
    private PacketEventsHook packetEventsHook;
    private VelocityA velocityCheck;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        this.dataManager = new DataManager();
        this.alertManager = new AlertManager(this);
        this.checkManager = new CheckManager(this, alertManager);
        this.velocityCheck = new VelocityA(this, dataManager, checkManager);

        FlyA flyCheck = new FlyA(this, checkManager);

        var pm = getServer().getPluginManager();
        pm.registerEvents(new MovementListener(this, dataManager, checkManager, flyCheck, velocityCheck), this);
        pm.registerEvents(new NoSlowA(dataManager, checkManager), this);
        pm.registerEvents(velocityCheck, this);

        this.packetEventsHook = new PacketEventsHook(this, checkManager);
        this.packetEventsHook.hook();

        var cmd = getCommand("magmaac");
        if (cmd != null) {
            AcCommand executor = new AcCommand(this, dataManager, alertManager);
            cmd.setExecutor(executor);
            cmd.setTabCompleter(executor);
        }

        getLogger().info("MagmaAC запущен (логи + автокик без автобана).");
    }

    @Override
    public void onDisable() {
        if (packetEventsHook != null) {
            packetEventsHook.unhook();
        }
        if (alertManager != null) {
            alertManager.shutdown();
        }
        getLogger().info("MagmaAC остановлен.");
    }

    public DataManager getDataManager() {
        return dataManager;
    }

    public AlertManager getAlertManager() {
        return alertManager;
    }

    public CheckManager getCheckManager() {
        return checkManager;
    }

    public PacketEventsHook getPacketEventsHook() {
        return packetEventsHook;
    }

    public VelocityA getVelocityCheck() {
        return velocityCheck;
    }
}
