package dev.traque.client;

import dev.traque.Traque;
import dev.traque.client.dummy.DummyClient;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

import java.util.List;

@Mod(value = Traque.ID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = Traque.ID, value = Dist.CLIENT)
public final class TraqueClient {
    public TraqueClient(IEventBus modBus) {
        SheathedWeaponLayer.install(modBus, ClientCombat::isOnBack, List.of(
                Traque.HUNTERS_GREATSWORD,
                Traque.EMBER_GREATSWORD,
                Traque.KEEN_GREATSWORD));
        ChargeAura.install(modBus);
        DummyClient.install(modBus);
    }

    @SubscribeEvent
    static void onSetup(FMLClientSetupEvent event) {
        event.enqueueWork(PlayerAnimations::registerLayer);
    }

    @SubscribeEvent
    static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(ClientCombat.GUARD_KEY);
        event.register(ClientCombat.SHEATHE_KEY);
        event.register(ClientRolls.ROLL_KEY);
    }

    @SubscribeEvent
    static void onRegisterLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(Traque.id("stamina"), StaminaBar::render);
    }
}
