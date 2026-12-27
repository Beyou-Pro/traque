package dev.wyverncraft.client;

import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.animation.layered.modifier.MirrorModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.SpeedModifier;
import com.zigythebird.playeranimcore.enums.PlayState;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.equipment.Equipment;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;

/** Plays our animations on players. An animation that does not exist is skipped silently. */
public final class PlayerAnimations {
    private static final ResourceLocation DRAW = Wyverncraft.id("great_sword_draw");
    private static final ResourceLocation SHEATHE = Wyverncraft.id("great_sword_sheathe");
    static final ResourceLocation ROLL = Wyverncraft.id("roll");
    static final ResourceLocation ROLL_ARMED = Wyverncraft.id("roll_armed");
    private static final ResourceLocation DOWNED = Wyverncraft.id("downed");
    private static final ResourceLocation DOWNED_ARMED = Wyverncraft.id("great_sword_downed");
    /** The weapon on the back is under the hunter, who lies a little higher and on one side. */
    private static final ResourceLocation DOWNED_ON_BACK = Wyverncraft.id("great_sword_downed_on_back");
    /** One per combo step. */
    private static final ResourceLocation[] CHARGES = {Wyverncraft.id("great_sword_charge"),
            Wyverncraft.id("great_sword_charge_heavy"), Wyverncraft.id("great_sword_charge_fall")};
    private static final ResourceLocation[] CLEAVES = {Wyverncraft.id("great_sword_cleave"),
            Wyverncraft.id("great_sword_cleave_heavy"), Wyverncraft.id("great_sword_cleave_fall")};
    private static final ResourceLocation SWEEP = Wyverncraft.id("great_sword_sweep");
    private static final ResourceLocation TACKLE = Wyverncraft.id("great_sword_tackle");
    private static final ResourceLocation BOUND = Wyverncraft.id("great_sword_bound");
    private static final ResourceLocation CHARGE_UPSWING = Wyverncraft.id("great_sword_charge_upswing");
    private static final ResourceLocation UPSWING = Wyverncraft.id("great_sword_upswing");
    private static final ResourceLocation GUARD = Wyverncraft.id("great_sword_guard");
    private static final ResourceLocation GUARD_HIT = Wyverncraft.id("great_sword_guard_hit");
    private static final ResourceLocation KICK = Wyverncraft.id("great_sword_kick");
    private static final ResourceLocation IDLE = Wyverncraft.id("great_sword_idle");
    private static final ResourceLocation WALK = Wyverncraft.id("great_sword_walk");

    /** The stone in the off hand and the weapon in the other one, or the opposite. */
    private static final ResourceLocation WHETSTONE = Wyverncraft.id("whetstone"), WHETSTONE_MAIN_HAND = Wyverncraft.id("whetstone_main_hand");

    private static final ResourceLocation COMBAT_LAYER = Wyverncraft.id("combat");
    private static final int COMBAT_PRIORITY = 1500;
    private static final int GUARD_FADE_TICKS = 4;
    /** From the end of a move into the next charge. The blade is behind after a tackle, so it has a longer way to go. */
    private static final int CHAIN_FADE_TICKS = 5, TACKLE_FADE_TICKS = 8;
    private static final float WALKING_SPEED = 0.05f;

    private PlayerAnimations() {}

    static void registerLayer() {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(COMBAT_LAYER, COMBAT_PRIORITY, CombatLayer::new);
    }

    /** Plays the animation of a stance that just began. Rolls and the ready pose are played by their own callers. */
    static void playFor(AbstractClientPlayer player, CombatState state) {
        switch (state.stance()) {
            case DRAWING -> play(player, DRAW);
            case SHEATHING -> play(player, SHEATHE);
            case CHARGING -> charge(player, CHARGES[state.combo()]);
            case CLEAVING -> fadeTo(player, CLEAVES[state.combo()], 2);
            case SWEEPING -> fadeTo(player, SWEEP, 3);
            case TACKLING -> fadeTo(player, TACKLE, 3);
            case LEAPING -> fadeTo(player, BOUND, 3);
            case COILING -> fadeTo(player, CHARGE_UPSWING, 4);
            case RISING -> fadeTo(player, UPSWING, 2);
            case GUARDING -> fadeTo(player, GUARD, 3);
            case KICKING -> fadeTo(player, KICK, 2);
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
            layer.pace.speed = switch (state.stance()) {
                case CHARGING, COILING -> 1 / state.handling().chargeTime();
                case SHEATHING -> (float) CombatRules.SHEATHE_TICKS / state.handling().sheatheTicks();
                case DOWNED -> state.ticks() < CombatRules.DOWNED_LANDS ? 1 : state.handling().risingPace();
                default -> 1;
            };
        }
    }

    /** The guard takes a blow, then settles again. */
    public static void guardHit(AbstractClientPlayer player) {
        fadeTo(player, GUARD_HIT, 1);
    }

    static void play(AbstractClientPlayer player, ResourceLocation animation) {
        fadeTo(player, animation, 2);
    }

    /** Whoever starts watching later sees the hunter already on the ground. */
    private static void fall(AbstractClientPlayer player, CombatState state) {
        var layer = combatLayer(player);
        if (layer != null) {
            boolean onBack = !Equipment.weapon(player).isEmpty();
            var animation = state.armed() ? DOWNED_ARMED : onBack ? DOWNED_ON_BACK : DOWNED;
            if (state.ticks() == 0) {
                layer.fadeTo(animation, 2, false);
            } else {
                layer.startAt(animation, (int) state.handling().fall(state.ticks()));
            }
        }
    }

    private static void charge(AbstractClientPlayer player, ResourceLocation animation) {
        var layer = combatLayer(player);
        if (layer != null && TACKLE.equals(layer.playing)) {
            layer.fadeTo(animation, TACKLE_FADE_TICKS, true);
        } else {
            fadeTo(player, animation, CHAIN_FADE_TICKS);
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
            layer.stopTriggeredAnimation();
        }
    }

    /** Called every tick while the weapon is out: fades into the standing or walking pose when it changes. */
    static void holdGuard(AbstractClientPlayer player) {
        var layer = combatLayer(player);
        var wanted = player.walkAnimation.speed() > WALKING_SPEED ? WALK : IDLE;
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
            if (triggerAnimation(animation, ticks)) {
                playing = animation;
            }
        }

        private void fadeTo(ResourceLocation animation, int ticks, boolean slowStart) {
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
