package dev.wyverncraft.client;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.client.aim.AimMark;
import dev.wyverncraft.client.aim.PartWheel;
import dev.wyverncraft.client.beast.BeastClient;
import dev.wyverncraft.client.camera.CameraConfig;
import dev.wyverncraft.client.camera.CameraScreen;
import dev.wyverncraft.client.camera.HuntingCamera;
import dev.wyverncraft.client.dummy.DummyClient;
import dev.wyverncraft.client.forge.ForgeScreen;
import dev.wyverncraft.client.hub.FolkClient;
import dev.wyverncraft.client.hunt.ClientHunts;
import dev.wyverncraft.client.hunt.HuntScreen;
import dev.wyverncraft.forge.Forge;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@Mod(value = Wyverncraft.ID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
public final class WyverncraftClient {
    public WyverncraftClient(IEventBus modBus, ModContainer mod) {
        CameraConfig.install(modBus, mod);
        // The button of the list of mods.
        mod.registerExtensionPoint(IConfigScreenFactory.class, (container, parent) -> new CameraScreen(parent));
        modBus.addListener(ArmourModel::register);
        modBus.addListener((RegisterMenuScreensEvent event) -> event.register(Forge.MENU.get(), ForgeScreen::new));
        BeltLayer.install(modBus);
        SheathedWeaponLayer.install(modBus);
        ChargeAura.install(modBus);
        AilmentClient.install(modBus);
        EffectsConfig.install(mod);
        DummyClient.install(modBus);
        BeastClient.install(modBus);
        FolkClient.install(modBus);
    }

    @SubscribeEvent
    static void onSetup(FMLClientSetupEvent event) {
        event.enqueueWork(PlayerAnimations::registerLayer);
        event.enqueueWork(WeaponLooks::registerPower);
    }

    @SubscribeEvent
    static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(ClientCombat.GUARD_KEY);
        event.register(ClientCombat.SHEATHE_KEY);
        event.register(ClientCombat.FOCUS_KEY);
        event.register(ClientRolls.ROLL_KEY);
        event.register(MenuScreen.KEY);
        event.register(SkillsScreen.KEY);
        event.register(PartWheel.KEY);
        event.register(HuntingCamera.SHOULDER_KEY);
        event.register(CameraScreen.KEY);
        event.register(HuntScreen.KEY);
        event.register(ComboHelp.KEY);
    }

    @SubscribeEvent
    static void onRegisterLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(Wyverncraft.id("hunting_bars"), HuntingBars::render);
        event.registerAboveAll(Wyverncraft.id("sharpness"), SharpnessBar::render);
        event.registerAboveAll(Wyverncraft.id("skills"), SkillMarks::render);
        // It follows the monster, maybe behind the hotbar.
        event.registerBelow(VanillaGuiLayers.HOTBAR, Wyverncraft.id("aim"), AimMark::render);
        event.registerAboveAll(Wyverncraft.id("part_wheel"), PartWheel::render);
        event.registerAboveAll(Wyverncraft.id("carving"), ClientCarving::render);
        event.registerAboveAll(Wyverncraft.id("combo_help"), ComboHelp::render);
        event.registerAboveAll(Wyverncraft.id("hunt"), ClientHunts::render);
    }
}
