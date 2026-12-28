package dev.wyverncraft.client.hub.social;

import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import com.zigythebird.playeranimcore.enums.PlayState;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.client.PoseFade;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;

/** The bodies of two hunters who wrestle: one animation for each step of the balance, and a short fade from one to the next. */
final class WrestlingPoses {
    /** On each side of the balance, must match {@code make_animations.py}. */
    private static final int STEPS = 6;
    private static final int FADE_TICKS = 4;
    private static final ResourceLocation LAYER = Wyverncraft.id("arm_wrestling");
    /** Over the combat. */
    private static final int PRIORITY = 1600;

    private WrestlingPoses() {}

    static void registerLayer() {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(LAYER, PRIORITY, Layer::new);
    }

    /** @param lead of this hunter, from -1 to 1 */
    static void show(AbstractClientPlayer player, float lead) {
        var animation = Wyverncraft.id("arm_wrestling_" + (STEPS + Math.round(lead * STEPS)));
        if (layer(player) instanceof Layer layer && !animation.equals(layer.playing) && PlayerAnimResources.hasAnimation(animation)) {
            layer.playing = animation;
            var fade = PoseFade.from(layer, FADE_TICKS, false);
            layer.removeModifierIf(modifier -> modifier instanceof PoseFade);
            layer.replaceAnimationWithFade(fade, animation);
        }
    }

    static void stop(AbstractClientPlayer player) {
        if (layer(player) instanceof Layer layer) {
            layer.playing = null;
            layer.stopTriggeredAnimation();
        }
    }

    private static Object layer(AbstractClientPlayer player) {
        return PlayerAnimationAccess.getPlayerAnimationLayer(player, LAYER);
    }

    /** Always the right hands, or they would not meet. */
    private static final class Layer extends PlayerAnimationController {
        private ResourceLocation playing;

        private Layer(AbstractClientPlayer player) {
            super(player, (controller, data, setter) -> PlayState.STOP);
            setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL);
            setFirstPersonConfiguration(new FirstPersonConfiguration(true, false, false, false, true));
        }
    }
}
