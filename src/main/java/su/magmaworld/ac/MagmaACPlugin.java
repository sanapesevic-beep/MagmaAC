package su.magmaworld.ac;

import org.bukkit.plugin.java.JavaPlugin;
import su.magmaworld.ac.check.FlyA;
import su.magmaworld.ac.check.NoSlowA;
import su.magmaworld.ac.check.VelocityA;
import su.magmaworld.ac.command.AcCommand;
import su.magmaworld.ac.command.ReportCommand;
import su.magmaworld.ac.data.DataManager;
import su.magmaworld.ac.gui.ReportsGui;
import su.magmaworld.ac.hook.PacketEventsHook;
import su.magmaworld.ac.listener.MovementListener;
import su.magmaworld.ac.manager.AlertManager;
import su.magmaworld.ac.manager.CheckManager;
import su.magmaworld.ac.manager.ProfileManager;
import su.magmaworld.ac.manager.ReportManager;

public class MagmaACPlugin extends JavaPlugin {

    private DataManager dataManager;
    private AlertManager alertManager;
    private CheckManager checkManager;
    private ReportManager reportManager;
    private ProfileManager profileManager;
    private PacketEventsHook packetEventsHook;
    private VelocityA velocityCheck;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        this.dataManager = new DataManager();
        this.alertManager = new AlertManager(this);
        this.checkManager = new CheckManager(this, alertManager);
        this.reportManager = new ReportManager(this);
        this.profileManager = new ProfileManager(this);
        this.velocityCheck = new VelocityA(this, dataManager, checkManager);

        FlyA flyCheck = new FlyA(this, checkManager);
        ReportsGui reportsGui = new ReportsGui(this, reportManager);

        var pm = getServer().getPluginManager();
        pm.registerEvents(new MovementListener(this, dataManager, checkManager, flyCheck, velocityCheck), this);
        pm.registerEvents(new NoSlowA(dataManager, checkManager), this);
        pm.registerEvents(velocityCheck, this);
        pm.registerEvents(reportsGui, this);

        this.packetEventsHook = new PacketEventsHook(this, checkManager);
        this.packetEventsHook.hook();

        var acCmd = getCommand("magmaac");
        if (acCmd != null) {
            AcCommand executor = new AcCommand(this, dataManager, alertManager);
            acCmd.setExecutor(executor);
            acCmd.setTabCompleter(executor);
        }

        ReportCommand reportExecutor = new ReportCommand(this, reportManager, reportsGui);
        var reportCmd = getCommand("report");
        if (reportCmd != null) {
            reportCmd.setExecutor(reportExecutor);
            reportCmd.setTabCompleter(reportExecutor);
        }
        var reportsCmd = getCommand("reports");
        if (reportsCmd != null) {
            reportsCmd.setExecutor(reportExecutor);
        }

        getLogger().info("MagmaAC запущен (LEARNING -> LIVE, профили PvP, талисманы).");
    }

    @Override
    public void onDisable() {
        if (packetEventsHook != null) {
            packetEventsHook.unhook();
        }
        if (profileManager != null) {
            profileManager.save();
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

    public ReportManager getReportManager() {
        return reportManager;
    }

    public ProfileManager getProfileManager() {
        return profileManager;
    }

    public PacketEventsHook getPacketEventsHook() {
        return packetEventsHook;
    }

    public VelocityA getVelocityCheck() {
        return velocityCheck;
    }
}
