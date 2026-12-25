package dev.traque.client;

import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.enums.PlayState;
import dev.traque.Traque;
import dev.traque.combat.rules.CombatState;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;

/** Plays our animations on players. An animation that does not exist is skipped silently. */
public final class PlayerAnimations {
    private static final ResourceLocation DRAW = Traque.id("great_sword_draw");
    private static final ResourceLocation SHEATHE = Traque.id("great_sword_sheathe");
    static final ResourceLocation ROLL = Traque.id("roll");
    static final ResourceLocation ROLL_ARMED = Traque.id("roll_armed");
    /** One per combo step. */
    private static final ResourceLocation[] CHARGES = {Traque.id("great_sword_charge"),
            Traque.id("great_sword_charge_heavy"), Traque.id("great_sword_charge_fall")};
    private static final ResourceLocation[] CLEAVES = {Traque.id("great_sword_cleave"),
            Traque.id("great_sword_cleave_heavy"), Traque.id("great_sword_cleave_fall")};
    private static final ResourceLocation SWEEP = Traque.id("great_sword_sweep");
    private static final ResourceLocation TACKLE = Traque.id("great_sword_tackle");
    private static final ResourceLocation BOUND = Traque.id("great_sword_bound");
    private static final ResourceLocation CHARGE_UPSWING = Traque.id("great_sword_charge_upswing");
    private static final ResourceLocation UPSWING = Traque.id("great_sword_upswing");
    private static final ResourceLocation GUARD = Traque.id("great_sword_guard");
    private static final ResourceLocation GUARD_HIT = Traque.id("great_sword_guard_hit");
    private static final ResourceLocation KICK = Traque.id("great_sword_kick");
    private static final ResourceLocation IDLE = Traque.id("great_sword_idle");
    private static final ResourceLocation WALK = Traque.id("great_sword_walk");

    private static final ResourceLocation COMBAT_LAYER = Traque.id("combat");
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
            case SHEATHED -> stop(player);
            case DRAWN, ROLLING -> {}
        }
    }

    /** The guard takes a blow, then settles again. */
    public static void guardHit(AbstractClientPlayer player) {
        fadeTo(player, GUARD_HIT, 1);
    }

    static void play(AbstractClientPlayer player, ResourceLocation animation) {
        fadeTo(player, animation, 2);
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

    private static CombatLayer combatLayer(AbstractClientPlayer player) {
        return (CombatLayer) PlayerAnimationAccess.getPlayerAnimationLayer(player, COMBAT_LAYER);
    }

    private static final class CombatLayer extends PlayerAnimationController {
        /** The last animation started, null once stopped. */
        private ResourceLocation playing;

        private CombatLayer(AbstractClientPlayer player) {
            super(player, (controller, data, setter) -> PlayState.STOP);
        }

        private void fadeTo(ResourceLocation animation, int ticks, boolean slowStart) {
            if (PlayerAnimResources.hasAnimation(animation)) {
                playing = animation;
                var fade = PoseFade.from(this, ticks, slowStart);
                removeModifierIf(modifier -> modifier instanceof PoseFade);
                replaceAnimationWithFade(fade, animation);
            }
        }
    }
}
