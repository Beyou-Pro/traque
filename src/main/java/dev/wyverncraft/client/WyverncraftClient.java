package dev.wyverncraft.client;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.client.beast.BeastClient;
import dev.wyverncraft.client.dummy.DummyClient;
import dev.wyverncraft.client.forge.ForgeScreen;
import dev.wyverncraft.forge.Forge;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@Mod(value = Wyverncraft.ID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
public final class WyverncraftClient {
    public WyverncraftClient(IEventBus modBus) {
        modBus.addListener(ArmourModel::register);
        modBus.addListener((RegisterMenuScreensEvent event) -> event.register(Forge.MENU.get(), ForgeScreen::new));
        BeltLayer.install(modBus);
        SheathedWeaponLayer.install(modBus);
        ChargeAura.install(modBus);
        DummyClient.install(modBus);
        BeastClient.install(modBus);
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
        event.register(SkillsScreen.KEY);
    }

    @SubscribeEvent
    static void onRegisterLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(Wyverncraft.id("hunting_bars"), HuntingBars::render);
        event.registerAboveAll(Wyverncraft.id("sharpness"), SharpnessBar::render);
        event.registerAboveAll(Wyverncraft.id("skills"), SkillMarks::render);
        event.registerAboveAll(Wyverncraft.id("carving"), ClientCarving::render);
    }
}
