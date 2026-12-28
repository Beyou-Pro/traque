package dev.wyverncraft.api;

import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Asks whether something holds this hunter: a game at a table, a scene. Cancel it to say yes. A busy hunter neither draws nor fights, and a weapon
 * already out is put away; its hands look empty. Sent on the game bus, on both sides and several times per tick: answer fast, and the same on both sides.
 */
public final class HunterBusyEvent extends PlayerEvent implements ICancellableEvent {
    private HunterBusyEvent(Player player) {
        super(player);
    }

    public static boolean isBusy(Player player) {
        return NeoForge.EVENT_BUS.post(new HunterBusyEvent(player)).isCanceled();
    }
}
