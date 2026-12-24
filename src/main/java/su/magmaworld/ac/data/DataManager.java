package su.magmaworld.ac.data;

import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class DataManager {

    private final Map<UUID, PlayerData> profiles = new ConcurrentHashMap<>();

    public PlayerData getOrCreate(Player player) {
        return profiles.computeIfAbsent(player.getUniqueId(), id -> new PlayerData(player));
    }

    public PlayerData get(UUID uuid) {
        return profiles.get(uuid);
    }

    public void remove(UUID uuid) {
        profiles.remove(uuid);
    }

    public void clear() {
        profiles.clear();
    }
}
