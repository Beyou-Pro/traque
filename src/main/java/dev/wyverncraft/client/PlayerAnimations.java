package dev.wyverncraft.client;

import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.animation.layered.modifier.MirrorModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.SpeedModifier;
import com.zigythebird.playeranimcore.enums.PlayState;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.api.client.WeaponLook.Pose;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.equipment.Equipment;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;

/** Plays the animations of the {@link WeaponLooks weapons} on players. An animation that does not exist is skipped silently. */
public final class PlayerAnimations {
    static final ResourceLocation ROLL = Wyverncraft.id("roll");
    static final ResourceLocation ROLL_ARMED = Wyverncraft.id("roll_armed");
    /** Without a weapon. */
    private static final ResourceLocation DOWNED = Wyverncraft.id("downed");

    /** The stone in the off hand and the weapon in the other one, or the opposite. */
    private static final ResourceLocation WHETSTONE = Wyverncraft.id("whetstone"), WHETSTONE_MAIN_HAND = Wyverncraft.id("whetstone_main_hand");

    private static final ResourceLocation COMBAT_LAYER = Wyverncraft.id("combat");
    private static final int COMBAT_PRIORITY = 1500;
    private static final int GUARD_FADE_TICKS = 4;
    private static final float WALKING_SPEED = 0.05f;
    private static final float STOPPED = 0.02f, CATCHING_UP = 1.98f;

    private PlayerAnimations() {}

    static void registerLayer() {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(COMBAT_LAYER, COMBAT_PRIORITY, CombatLayer::new);
    }

    /** Plays the animation of a stance that just began. Rolls and the ready pose are played by their own callers. */
    static void playFor(AbstractClientPlayer player, CombatState state) {
        switch (state.stance()) {
            case DRAWING -> play(player, WeaponLooks.pose(player, Pose.DRAW));
            case SHEATHING -> play(player, WeaponLooks.pose(player, Pose.SHEATHE));
            case CHARGING, ATTACKING -> move(player, state);
            case GUARDING -> fadeTo(player, WeaponLooks.pose(player, Pose.GUARD), 3);
            case DOWNED -> fall(player, state);
            case SHEATHED -> stop(player);
            case DRAWN, ROLLING -> {}
        }
        keepPace(player, state);
    }

    /** Called every tick: the skills change how long some moves last. */
    static void keepPace(AbstractClientPlayer player, CombatState state) {
        var layer = combatLayer(player);
        if (layer != null) {
            if (layer.stopped > 0) {
                layer.stopped--;
                layer.late++;
                layer.pace.speed = STOPPED;
                return;
            }
            if (layer.late > 0) {
                layer.late--;
                layer.pace.speed = CATCHING_UP;
                return;
            }
            layer.pace.speed = switch (state.stance()) {
                case CHARGING -> 1 / state.handling().chargeTime();
                case SHEATHING -> (float) CombatRules.SHEATHE_TICKS / state.handling().sheatheTicks();
                case DOWNED -> state.ticks() < CombatRules.DOWNED_LANDS ? 1 : state.handling().risingPace();
                default -> 1;
            };
        }
    }

    /** The weapon meets something heavy: it seems to stop for a moment, then catches up. Nothing else waits for it. */
    static void stopFor(AbstractClientPlayer player, int ticks) {
        var layer = combatLayer(player);
        if (layer != null && ticks > 0) {
            layer.stopped = ticks;
            layer.late = 0;
        }
    }

    /** The guard takes a blow, then settles again. */
    public static void guardHit(AbstractClientPlayer player) {
        fadeTo(player, WeaponLooks.pose(player, Pose.GUARD_HIT), 1);
    }

    static void play(AbstractClientPlayer player, ResourceLocation animation) {
        fadeTo(player, animation, 2);
    }

    /** Whoever starts watching later sees the hunter already on the ground. */
    private static void fall(AbstractClientPlayer player, CombatState state) {
        var layer = combatLayer(player);
        if (layer != null) {
            boolean onBack = !Equipment.weapon(player).isEmpty();
            var animation = state.armed() ? WeaponLooks.pose(player, Pose.DOWNED) : onBack ? WeaponLooks.pose(player, Pose.DOWNED_ON_BACK) : DOWNED;
            if (state.ticks() == 0) {
                layer.fadeTo(animation, 2, false);
            } else {
                layer.startAt(animation, (int) state.handling().fall(state.ticks()));
            }
        }
    }

    private static void move(AbstractClientPlayer player, CombatState state) {
        var layer = combatLayer(player);
        if (layer != null) {
            var motion = WeaponLooks.move(player, state);
            // Only straight from that move: the pose in between is an animation too.
            int linger = layer.move == null ? 0 : WeaponLooks.of(player).linger(layer.move, state.move());
            layer.fadeTo(motion.animation(), linger > 0 ? linger : motion.fade(), linger > 0);
            layer.move = state.move();
        }
    }

    private static void fadeTo(AbstractClientPlayer player, ResourceLocation animation, int ticks) {
        var layer = combatLayer(player);
        if (layer != null) {
            layer.fadeTo(animation, ticks, false);
        }
    }

    static void stop(AbstractClientPlayer player) {
        var layer = combatLayer(player);
        if (layer != null) {
            layer.playing = null;
            layer.move = null;
            layer.stopTriggeredAnimation();
        }
    }

    /** Called every tick while the weapon is out: fades into the standing or walking pose when it changes. */
    static void holdGuard(AbstractClientPlayer player) {
        var layer = combatLayer(player);
        var wanted = WeaponLooks.pose(player, player.walkAnimation.speed() > WALKING_SPEED ? Pose.WALK : Pose.IDLE);
        if (layer != null && !wanted.equals(layer.playing)) {
            layer.fadeTo(wanted, GUARD_FADE_TICKS, false);
        }
    }

    /** Called every tick. */
    static void sharpen(AbstractClientPlayer player, boolean active, boolean stoneInMainHand) {
        var layer = combatLayer(player);
        if (layer == null) {
            return;
        }
        if (active) {
            var wanted = stoneInMainHand ? WHETSTONE_MAIN_HAND : WHETSTONE;
            if (!wanted.equals(layer.playing)) {
                layer.fadeTo(wanted, 3, false);
            }
        } else if (WHETSTONE.equals(layer.playing) || WHETSTONE_MAIN_HAND.equals(layer.playing)) {
            stop(player);
        }
    }

    private static CombatLayer combatLayer(AbstractClientPlayer player) {
        return (CombatLayer) PlayerAnimationAccess.getPlayerAnimationLayer(player, COMBAT_LAYER);
    }

    private static final class CombatLayer extends PlayerAnimationController {
        /** The last animation started, null once stopped. */
        private ResourceLocation playing;
        /** Name of the attack or charge that it shows, null for anything else. */
        private String move;
        /** Ticks that it still stops, and those it has to make up for. */
        private int stopped, late;
        /** Our animations are made for the right hand. */
        private final MirrorModifier leftHanded = new MirrorModifier();
        private final SpeedModifier pace = new SpeedModifier(1);

        private CombatLayer(AbstractClientPlayer player) {
            super(player, (controller, data, setter) -> PlayState.STOP);
            leftHanded.enabled = false;
            addModifierLast(leftHanded);
            addModifierLast(pace);
        }

        private void startAt(ResourceLocation animation, int ticks) {
            leftHanded.enabled = isLeftHanded();
            move = null;
            if (triggerAnimation(animation, ticks)) {
                playing = animation;
            }
        }

        private void fadeTo(ResourceLocation animation, int ticks, boolean slowStart) {
            move = null;
            stopped = 0;
            late = 0;
            if (PlayerAnimResources.hasAnimation(animation)) {
                playing = animation;
                // The fade works on the pose before it is mirrored.
                leftHanded.enabled = false;
                var fade = PoseFade.from(this, ticks, slowStart);
                removeModifierIf(modifier -> modifier instanceof PoseFade);
                replaceAnimationWithFade(fade, animation);
                leftHanded.enabled = isLeftHanded();
            }
        }

        private boolean isLeftHanded() {
            return getPlayer().getMainArm() == HumanoidArm.LEFT;
        }
    }
}
