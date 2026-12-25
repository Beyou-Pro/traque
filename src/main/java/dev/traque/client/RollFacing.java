package dev.traque.client;

import dev.traque.Traque;
import dev.traque.combat.Combat;
import dev.traque.combat.Swings;
import dev.traque.combat.rules.Attacks;
import dev.traque.combat.rules.CombatState;
import dev.traque.combat.rules.Stance;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

/**
 * Draws a player facing the roll, or the attack that is locked in its direction. While charging or guarding the
 * body follows the view. Only while drawing: the camera and the real rotation do not move.
 */
@EventBusSubscriber(modid = Traque.ID, value = Dist.CLIENT)
final class RollFacing {
    private static Player turned;
    private static float body, bodyBefore, head, headBefore;

    private RollFacing() {}

    /** Last, so that a cancelled render never reaches us and always gets its Post. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onRender(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        CombatState state = Combat.get(player);
        float yaw;
        if (Swings.isSwinging(state)) {
            yaw = player.getData(Traque.SWING).yaw();
        } else if (state.stance() == Stance.ROLLING) {
            Vec3 direction = player.getData(Traque.ROLL_DIRECTION);
            if (direction == Vec3.ZERO) {
                return;
            }
            yaw = (float) Mth.atan2(-direction.x, direction.z) * Mth.RAD_TO_DEG;
        } else if (Attacks.isCharging(state) || state.stance() == Stance.GUARDING) {
            save(player);
            player.yBodyRot = player.yHeadRot;
            player.yBodyRotO = player.yHeadRotO;
            return;
        } else {
            return;
        }
        save(player);
        player.yBodyRot = player.yBodyRotO = player.yHeadRot = player.yHeadRotO = yaw;
    }

    private static void save(Player player) {
        turned = player;
        body = player.yBodyRot;
        bodyBefore = player.yBodyRotO;
        head = player.yHeadRot;
        headBefore = player.yHeadRotO;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onRendered(RenderPlayerEvent.Post event) {
        if (turned == event.getEntity()) {
            turned.yBodyRot = body;
            turned.yBodyRotO = bodyBefore;
            turned.yHeadRot = head;
            turned.yHeadRotO = headBefore;
            turned = null;
        }
    }
}
