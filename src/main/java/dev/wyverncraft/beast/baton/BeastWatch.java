package dev.wyverncraft.beast.baton;

import dev.wyverncraft.beast.GreatBeast;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** The operators who look at how the beasts work: their state above them, the ground that their attacks cover. Not saved. Server side. */
@EventBusSubscriber
public final class BeastWatch {
    public static final int REPORT_EVERY = 4;
    private static final double SEES_WITHIN = 96;
    private static final Map<UUID, Watched> WATCHERS = new HashMap<>();

    private BeastWatch() {}

    public static Watched of(ServerPlayer player) {
        return WATCHERS.getOrDefault(player.getUUID(), Watched.NOTHING);
    }

    static void watch(ServerPlayer player, Watched what) {
        if (what.equals(Watched.NOTHING) || !BeastBaton.mayDirect(player)) {
            WATCHERS.remove(player.getUUID());
        } else {
            WATCHERS.put(player.getUUID(), what);
        }
    }

    /** At each tick of a beast. */
    public static void report(GreatBeast<?, ?> beast) {
        if (beast.tickCount % REPORT_EVERY == 0 && beast.isAlive()) {
            send(beast, Watched::reports, () -> List.of(new BeastReport(beast.getId(), beast.report())));
        }
    }

    /** At each tick when an attack hurts. */
    public static void blow(Entity creature, Supplier<List<CustomPacketPayload>> covered) {
        send(creature, Watched::blows, covered);
    }

    private static void send(Entity from, Predicate<Watched> wants, Supplier<List<CustomPacketPayload>> what) {
        // Nobody looks, nearly always.
        if (WATCHERS.isEmpty()) {
            return;
        }
        List<ServerPlayer> watching = from.level().players().stream().filter(ServerPlayer.class::isInstance).map(ServerPlayer.class::cast)
                .filter(player -> wants.test(of(player)) && player.closerThan(from, SEES_WITHIN) && BeastBaton.mayDirect(player)).toList();
        if (!watching.isEmpty()) {
            List<CustomPacketPayload> sent = what.get();
            watching.forEach(player -> sent.forEach(one -> PacketDistributor.sendToPlayer(player, one)));
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        WATCHERS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onStop(ServerStoppedEvent event) {
        WATCHERS.clear();
    }
}
