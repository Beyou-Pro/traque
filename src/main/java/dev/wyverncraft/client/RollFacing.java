package dev.wyverncraft.client;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.Swings;
import dev.wyverncraft.combat.rules.Attacks;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.Stance;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

/**
 * Draws a player facing the roll, or the attack or fall that is locked in its direction. While charging or guarding the
 * body follows the view. Only while drawing: the camera and the real rotation do not move.
 */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
final class RollFacing {
    /** While standing up, the body turns back to where the player looks. */
    private static final int TURN_BACK_FROM = CombatRules.DOWNED_RISES + 6;

    /** From the middle of the player to the top of the head, in blocks. */
    private static final double LYING_LENGTH = 1.3;

    private static Player turned;
    private static boolean moved;
    private static float body, bodyBefore, head, headBefore;

    private RollFacing() {}

    /** Last, so that a cancelled render never reaches us and always gets its Post. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onRender(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        CombatState state = Combat.get(player);
        float yaw;
        if (Swings.isSwinging(state)) {
            yaw = player.getData(Wyverncraft.SWING).yaw();
        } else if (state.stance() == Stance.ROLLING) {
            Vec3 direction = player.getData(Wyverncraft.ROLL_DIRECTION);
            if (direction == Vec3.ZERO) {
                return;
            }
            yaw = (float) Mth.atan2(-direction.x, direction.z) * Mth.RAD_TO_DEG;
        } else if (state.stance() == Stance.DOWNED) {
            float ticks = state.handling().fall(state.ticks() + event.getPartialTick());
            float back = (ticks - TURN_BACK_FROM) / (CombatRules.DOWNED_TICKS - TURN_BACK_FROM);
            float locked = player.getData(Wyverncraft.SWING).yaw();
            float look = Mth.rotLerp(event.getPartialTick(), player.yHeadRotO, player.yHeadRot);
            keepOutOfWall(event, locked, ticks);
            yaw = Mth.rotLerp((float) Mth.smoothstep(Mth.clamp(back, 0, 1)), locked, look);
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

    /** A lying body is longer than the box of the player: draws it further from a wall right behind. */
    private static void keepOutOfWall(RenderPlayerEvent event, float yaw, float ticks) {
        float lying = Mth.clamp(Math.min((ticks - 2) / 6, (CombatRules.DOWNED_TICKS - 2 - ticks) / 10), 0, 1);
        Player player = event.getEntity();
        Vec3 ahead = Vec3.directionFromRotation(0, yaw);
        Vec3 waist = player.getPosition(event.getPartialTick()).add(0, 0.3, 0), top = waist.subtract(ahead.scale(LYING_LENGTH));
        var wall = player.level().clip(new ClipContext(waist, top, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (lying > 0 && wall.getType() != HitResult.Type.MISS) {
            Vec3 slide = ahead.scale(lying * wall.getLocation().distanceTo(top));
            event.getPoseStack().pushPose();
            event.getPoseStack().translate(slide.x, 0, slide.z);
            moved = true;
        }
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
            if (moved) {
                moved = false;
                event.getPoseStack().popPose();
            }
        }
    }
}
