package dev.traque.probe;

import dev.traque.Traque;
import dev.traque.combat.Combat;
import dev.traque.combat.rules.Stance;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Puts the armed hunter side-on, in front of the watcher, then gives it a golem to hit. */
@EventBusSubscriber(modid = Traque.ID)
final class ProbeServer {
    private static IronGolem golem;

    @SubscribeEvent
    static void onJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if ("server".equals(System.getProperty("traque.probe")) && event.getEntity() instanceof ServerPlayer player) {
            boolean hunter = player.getGameProfile().getName().equals("Hunter");
            player.teleportTo(player.serverLevel(), hunter ? 2 : 0.5, -60, hunter ? 0.5 : 5.5, hunter ? 90 : 180, hunter ? 0 : 10);
            if (hunter) {
                player.setGameMode(GameType.SURVIVAL);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Traque.HUNTERS_GREATSWORD.get()));
            }
        }
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!"server".equals(System.getProperty("traque.probe")) || !(event.getEntity() instanceof ServerPlayer player)
                || !player.getGameProfile().getName().equals("Hunter")) {
            return;
        }
        var level = player.serverLevel();
        var state = Combat.get(player);
        if (golem == null && state.stance() == Stance.DRAWING) {
            golem = EntityType.IRON_GOLEM.create(level);
            golem.setNoAi(true);
            golem.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            golem.setHealth(1000);
            golem.setPos(player.position().add(-2.3, 0, 0));
            level.addFreshEntity(golem);
        }
    }
}
