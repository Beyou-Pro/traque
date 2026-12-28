package dev.wyverncraft.client;

import dev.wyverncraft.HunterData;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.client.rules.Ease;
import dev.wyverncraft.combat.Aims;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.Swings;
import dev.wyverncraft.combat.rules.Attacks;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.Stance;
import net.minecraft.Util;
import net.minecraft.client.player.LocalPlayer;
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

import java.util.Map;
import java.util.WeakHashMap;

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

    private static final double TURN_HALF_LIFE = 0.03;
    /** Milliseconds. */
    private static final int FORGOTTEN_AFTER = 200;

    private enum Facing {
        FREE, BLOW, LOOK, PART
    }

    /** @param late degrees that were still to turn */
    private record Drawn(Facing facing, float wanted, float late, long at) {}

    /** How each player was last drawn. */
    private static final Map<Player, Drawn> DRAWN = new WeakHashMap<>();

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
            yaw = player.getData(HunterData.SWING).yaw();
            yaw += late(player, Facing.BLOW, yaw);
        } else if (state.stance() == Stance.ROLLING) {
            Vec3 direction = player.getData(HunterData.ROLL_DIRECTION);
            if (direction == Vec3.ZERO) {
                return;
            }
            yaw = (float) Mth.atan2(-direction.x, direction.z) * Mth.RAD_TO_DEG;
        } else if (state.stance() == Stance.DOWNED) {
            float ticks = state.handling().fall(state.ticks() + event.getPartialTick());
            float back = (ticks - TURN_BACK_FROM) / (CombatRules.DOWNED_TICKS - TURN_BACK_FROM);
            float locked = player.getData(HunterData.SWING).yaw();
            float look = Mth.rotLerp(event.getPartialTick(), player.yHeadRotO, player.yHeadRot);
            keepOutOfWall(event, locked, ticks);
            yaw = Mth.rotLerp((float) Mth.smoothstep(Mth.clamp(back, 0, 1)), locked, look);
        } else if (Attacks.isCharging(state) || state.stance() == Stance.GUARDING) {
            float look = Mth.rotLerp(event.getPartialTick(), player.yHeadRotO, player.yHeadRot);
            // Our own charge already faces the part it will go to. Nobody else knows it before the blow.
            yaw = player instanceof LocalPlayer && Attacks.isCharging(state) ? Aims.yaw(player, look) : look;
            yaw += late(player, yaw == look ? Facing.LOOK : Facing.PART, yaw);
        } else {
            // From an attack to a side, back to the look.
            float real = Mth.rotLerp(event.getPartialTick(), player.yBodyRotO, player.yBodyRot), late = late(player, Facing.FREE, real);
            if (late != 0) {
                save(player);
                player.yBodyRot += late;
                player.yBodyRotO += late;
                player.yHeadRot += late;
                player.yHeadRotO += late;
            }
            return;
        }
        save(player);
        player.yBodyRot = player.yBodyRotO = player.yHeadRot = player.yHeadRotO = yaw;
    }

    /**
     * How far from there the body is still drawn, in degrees. A blow may go far from where the hunter looked: the body turns there in a few
     * frames. What moves by itself, like the look, is followed without delay.
     *
     * @param wanted the yaw it is on its way to
     */
    private static float late(Player player, Facing facing, float wanted) {
        long now = Util.getMillis();
        Drawn last = DRAWN.get(player);
        boolean fresh = last != null && now - last.at < FORGOTTEN_AFTER;
        if (!fresh && facing == Facing.FREE) {
            DRAWN.remove(player);
            return 0;
        }
        float late = !fresh ? player.yBodyRot - wanted
                : facing != last.facing || facing == Facing.BLOW ? last.late + last.wanted - wanted : last.late;
        late = (float) Ease.towards(Mth.wrapDegrees(late), 0, TURN_HALF_LIFE, fresh ? (now - last.at) / 1000.0 : 0);
        if (facing == Facing.FREE && Math.abs(late) < 1) {
            DRAWN.remove(player);
            return 0;
        }
        DRAWN.put(player, new Drawn(facing, wanted, late, now));
        return late;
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
