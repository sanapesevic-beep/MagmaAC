package su.magmaworld.ac;

import org.bukkit.plugin.java.JavaPlugin;
import su.magmaworld.ac.command.AcCommand;
import su.magmaworld.ac.data.DataManager;
import su.magmaworld.ac.listener.MovementListener;
import su.magmaworld.ac.manager.AlertManager;
import su.magmaworld.ac.manager.CheckManager;

public class MagmaACPlugin extends JavaPlugin {

    private DataManager dataManager;
    private AlertManager alertManager;
    private CheckManager checkManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        this.dataManager = new DataManager();
        this.alertManager = new AlertManager(this);
        this.checkManager = new CheckManager(this, alertManager);

        var pm = getServer().getPluginManager();
        pm.registerEvents(new MovementListener(this, dataManager, checkManager), this);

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
}
