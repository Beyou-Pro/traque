package dev.traque.client;

import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.easing.EasingType;
import com.zigythebird.playeranimcore.enums.PlayState;
import dev.traque.Traque;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;

/** Plays our animations on players. An animation that does not exist is skipped silently. */
public final class PlayerAnimations {
    static final ResourceLocation DRAW = Traque.id("great_sword_draw");
    static final ResourceLocation SHEATHE = Traque.id("great_sword_sheathe");
    static final ResourceLocation ROLL = Traque.id("roll");
    static final ResourceLocation ROLL_ARMED = Traque.id("roll_armed");
    private static final ResourceLocation IDLE = Traque.id("great_sword_idle");
    private static final ResourceLocation WALK = Traque.id("great_sword_walk");

    private static final ResourceLocation COMBAT_LAYER = Traque.id("combat");
    private static final int COMBAT_PRIORITY = 1500;
    private static final int GUARD_FADE_TICKS = 4;
    private static final float WALKING_SPEED = 0.05f;

    private PlayerAnimations() {}

    static void registerLayer() {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(COMBAT_LAYER, COMBAT_PRIORITY, CombatLayer::new);
    }

    static void play(AbstractClientPlayer player, ResourceLocation animation) {
        var layer = combatLayer(player);
        if (layer != null && PlayerAnimResources.hasAnimation(animation)) {
            layer.guard = null;
            layer.triggerAnimation(animation);
        }
    }

    static void stop(AbstractClientPlayer player) {
        var layer = combatLayer(player);
        if (layer != null) {
            layer.guard = null;
            layer.stopTriggeredAnimation();
        }
    }

    /** Called every tick while the weapon is out: fades into the standing or walking guard when it changes. */
    static void holdGuard(AbstractClientPlayer player) {
        var layer = combatLayer(player);
        var wanted = player.walkAnimation.speed() > WALKING_SPEED ? WALK : IDLE;
        if (layer != null && !wanted.equals(layer.guard)) {
            layer.guard = wanted;
            layer.replaceAnimationWithFade(
                    AbstractFadeModifier.standardFadeIn(GUARD_FADE_TICKS, EasingType.LINEAR), wanted);
        }
    }

    private static CombatLayer combatLayer(AbstractClientPlayer player) {
        return (CombatLayer) PlayerAnimationAccess.getPlayerAnimationLayer(player, COMBAT_LAYER);
    }

    private static final class CombatLayer extends PlayerAnimationController {
        /** The guard being played, null during any other animation. */
        private ResourceLocation guard;

        private CombatLayer(AbstractClientPlayer player) {
            super(player, (controller, data, setter) -> PlayState.STOP);
        }
    }
}
