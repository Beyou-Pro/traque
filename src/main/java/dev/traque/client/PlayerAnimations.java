package dev.traque.client;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.enums.PlayState;
import dev.traque.Traque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;

public final class PlayerAnimations {
    private static final ResourceLocation COMBAT_LAYER = Traque.id("combat");
    private static final ResourceLocation HEAVY_SWING = Traque.id("heavy_swing");
    private static final int COMBAT_PRIORITY = 1500;

    private PlayerAnimations() {}

    static void registerLayer() {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(COMBAT_LAYER, COMBAT_PRIORITY,
                player -> new PlayerAnimationController(player, (controller, data, setter) -> PlayState.STOP));
    }

    public static void playSwing(int playerId) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.getEntity(playerId) instanceof AbstractClientPlayer player) {
            var layer = combatLayer(player);
            if (layer != null) {
                layer.triggerAnimation(HEAVY_SWING);
            }
        }
    }

    public static PlayerAnimationController combatLayer(AbstractClientPlayer player) {
        return (PlayerAnimationController) PlayerAnimationAccess.getPlayerAnimationLayer(player, COMBAT_LAYER);
    }
}
