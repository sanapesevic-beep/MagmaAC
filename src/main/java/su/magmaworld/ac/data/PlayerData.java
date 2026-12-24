package su.magmaworld.ac.data;

import org.bukkit.Location;
import org.bukkit.entity.Player;

public class PlayerData {

    private final Player player;
    private Location lastLocation;
    private Location lastGroundLocation;

    private long lastTeleportTime;
    private long lastVelocityTime;
    private long lastDamageTime;

    private int airTicks;

    public PlayerData(Player player) {
        this.player = player;
        this.lastLocation = player.getLocation();
        this.lastGroundLocation = player.getLocation();
    }

    public boolean isExemptFromMovement() {
        long now = System.currentTimeMillis();
        return player.isFlying()
                || player.getAllowFlight()
                || player.isGliding()
                || player.isInsideVehicle()
                || (now - lastTeleportTime < 1000L)
                || (now - lastVelocityTime < 800L);
    }

    public Player getPlayer() {
        return player;
    }

    public Location getLastLocation() {
        return lastLocation;
    }

    public void setLastLocation(Location lastLocation) {
        this.lastLocation = lastLocation;
    }

    public Location getLastGroundLocation() {
        return lastGroundLocation;
    }

    public void setLastGroundLocation(Location lastGroundLocation) {
        this.lastGroundLocation = lastGroundLocation;
    }

    public void markTeleport() {
        this.lastTeleportTime = System.currentTimeMillis();
    }

    public void markVelocity() {
        this.lastVelocityTime = System.currentTimeMillis();
    }

    public void markDamage() {
        this.lastDamageTime = System.currentTimeMillis();
    }

    public long getLastDamageTime() {
        return lastDamageTime;
    }

    public int getAirTicks() {
        return airTicks;
    }

    public void incrementAirTicks() {
        this.airTicks++;
    }

    public void resetAirTicks() {
        this.airTicks = 0;
    }
}
