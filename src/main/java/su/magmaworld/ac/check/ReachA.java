package su.magmaworld.ac.check;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import su.magmaworld.ac.manager.CheckManager;

public class ReachA extends PacketListenerAbstract {

    private final CheckManager checkManager;

    public ReachA(CheckManager checkManager) {
        this.checkManager = checkManager;
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() != PacketType.Play.Client.INTERACT_ENTITY) {
            return;
        }

        WrapperPlayClientInteractEntity packet = new WrapperPlayClientInteractEntity(event);
        if (packet.getAction() != WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
            return;
        }

        Player attacker = event.getPlayer();
        if (attacker == null || attacker.getGameMode() == GameMode.CREATIVE) {
            return;
        }

        int targetId = packet.getEntityId();
        int ping = Math.max(0, attacker.getPing());

        // В PacketEvents событие асинхронное, поэтому ищем сущность в основном потоке
        Bukkit.getScheduler().runTask(
                Bukkit.getPluginManager().getPlugin("MagmaAC"),
                () -> {
                    if (!attacker.isOnline()) {
                        return;
                    }

                    Entity target = null;
                    for (Entity e : attacker.getNearbyEntities(8.0, 8.0, 8.0)) {
                        if (e.getEntityId() == targetId) {
                            target = e;
                            break;
                        }
                    }
                    if (target == null) {
                        return;
                    }

                    double dist = attacker.getEyeLocation().distance(
                            target.getLocation().add(0.0, target.getHeight() * 0.5, 0.0)
                    );

                    // Базовый лимит 3.15 + небольшой запас на пинг и движение хитбокса
                    double limit = 3.15 + Math.min(0.6, ping * 0.0025);

                    if (dist > limit) {
                        checkManager.flag(attacker, "ReachA", 2.0,
                                String.format("dist=%.2f lim=%.2f", dist, limit));
                    } else {
                        checkManager.decay(attacker, "ReachA", 0.1);
                    }
                }
        );
    }
}
