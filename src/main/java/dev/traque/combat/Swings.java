package dev.traque.combat;

import dev.traque.Traque;
import net.minecraft.world.entity.player.Player;

public final class Swings {
    public static final int SWING_TICKS = 24;

    private Swings() {}

    /** Server side. Starts a swing if the player is able to, and tells whether it did. */
    public static boolean tryStart(Player player) {
        long now = player.level().getGameTime();
        if (!player.isAlive() || player.isSpectator() || now < player.getData(Traque.NEXT_SWING)) {
            return false;
        }
        player.setData(Traque.NEXT_SWING, now + SWING_TICKS);
        return true;
    }
}
