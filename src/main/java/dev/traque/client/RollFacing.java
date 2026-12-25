package dev.traque.client;

import dev.traque.Traque;
import dev.traque.combat.Combat;
import dev.traque.combat.rules.Stance;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

/** Draws a rolling player facing the roll. Only while drawing: the camera and the real rotation do not move. */
@EventBusSubscriber(modid = Traque.ID, value = Dist.CLIENT)
final class RollFacing {
    private static Player turned;
    private static float body, bodyBefore, head, headBefore;

    private RollFacing() {}

    /** Last, so that a cancelled render never reaches us and always gets its Post. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onRender(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        if (Combat.get(player).stance() != Stance.ROLLING) {
            return;
        }
        Vec3 direction = player.getData(Traque.ROLL_DIRECTION);
        if (direction == Vec3.ZERO) {
            return;
        }
        turned = player;
        body = player.yBodyRot;
        bodyBefore = player.yBodyRotO;
        head = player.yHeadRot;
        headBefore = player.yHeadRotO;
        float yaw = (float) Mth.atan2(-direction.x, direction.z) * Mth.RAD_TO_DEG;
        player.yBodyRot = player.yBodyRotO = player.yHeadRot = player.yHeadRotO = yaw;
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
