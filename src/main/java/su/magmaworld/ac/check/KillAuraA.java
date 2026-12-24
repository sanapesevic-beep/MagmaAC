package su.magmaworld.ac.check;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import su.magmaworld.ac.manager.CheckManager;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class KillAuraA extends PacketListenerAbstract {

    private final CheckManager checkManager;
    private final Map<UUID, Float> lastYaw = new ConcurrentHashMap<>();
    private final Map<UUID, Float> lastPitch = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastAttackTime = new ConcurrentHashMap<>();

    public KillAuraA(CheckManager checkManager) {
        this.checkManager = checkManager;
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        Player player = event.getPlayer();
        if (player == null || player.getGameMode() == GameMode.CREATIVE) {
            return;
        }

        UUID uuid = player.getUniqueId();

        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            WrapperPlayClientPlayerFlying flying = new WrapperPlayClientPlayerFlying(event);
            if (flying.hasRotationChanged()) {
                lastYaw.put(uuid, flying.getLocation().getYaw());
                lastPitch.put(uuid, flying.getLocation().getPitch());
            }
            return;
        }

        if (event.getPacketType() != PacketType.Play.Client.INTERACT_ENTITY) {
            return;
        }

        WrapperPlayClientInteractEntity packet = new WrapperPlayClientInteractEntity(event);
        if (packet.getAction() != WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
            return;
        }

        long now = System.currentTimeMillis();
        Long prevAttack = lastAttackTime.put(uuid, now);
        if (prevAttack == null || now - prevAttack > 1500L) {
            return;
        }

        Float prevYaw = lastYaw.get(uuid);
        Float prevPitch = lastPitch.get(uuid);
        if (prevYaw == null || prevPitch == null) {
            return;
        }

        float currentYaw = player.getLocation().getYaw();
        float currentPitch = player.getLocation().getPitch();

        float deltaYaw = Math.abs(wrapAngle(currentYaw - prevYaw));
        float deltaPitch = Math.abs(currentPitch - prevPitch);

        // Резкий доворот камеры при активном спаме ударов (снап-аим)
        if (deltaYaw > 65.0f && deltaPitch > 12.0f) {
            checkManager.flag(player, "KillAuraA", 2.5,
                    String.format("dYaw=%.1f dPitch=%.1f", deltaYaw, deltaPitch));
        } else {
            checkManager.decay(player, "KillAuraA", 0.1);
        }
    }

    private float wrapAngle(float angle) {
        angle %= 360.0f;
        if (angle >= 180.0f) angle -= 360.0f;
        if (angle < -180.0f) angle += 360.0f;
        return angle;
    }
}
