package su.magmaworld.ac.check;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import su.magmaworld.ac.manager.CheckManager;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class TimerA extends PacketListenerAbstract {

    private final CheckManager checkManager;
    private final Map<UUID, Long> lastPacketTime = new ConcurrentHashMap<>();
    private final Map<UUID, Double> balance = new ConcurrentHashMap<>();

    public TimerA(CheckManager checkManager) {
        this.checkManager = checkManager;
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (!WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            return;
        }

        Player player = event.getPlayer();
        if (player == null || player.getGameMode() == GameMode.CREATIVE) {
            return;
        }

        UUID uuid = player.getUniqueId();
        long now = System.currentTimeMillis();
        Long prev = lastPacketTime.put(uuid, now);
        if (prev == null) {
            return;
        }

        long delta = now - prev;
        if (delta <= 0L || delta > 500L) {
            return;
        }

        // Нормальный интервал пакета движения — около 50 мс (20 тиков/сек).
        // Баланс копится, если пакеты летят заметно чаще нормы.
        double currentBalance = balance.getOrDefault(uuid, 0.0);
        currentBalance += (50.0 - delta);
        currentBalance = Math.max(-250.0, Math.min(250.0, currentBalance));
        balance.put(uuid, currentBalance);

        if (currentBalance > 140.0) {
            double multiplier = 50.0 / Math.max(1.0, delta);
            balance.put(uuid, 40.0);
            checkManager.flag(player, "TimerA", 2.0,
                    String.format("bal=%.0f mult=%.2f", currentBalance, multiplier));
        } else {
            checkManager.decay(player, "TimerA", 0.05);
        }
    }
}
