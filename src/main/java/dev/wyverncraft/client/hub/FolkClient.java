package dev.wyverncraft.client.hub;

import dev.wyverncraft.client.hub.RegisterTownsfolkLooksEvent.Look;
import dev.wyverncraft.hub.folk.Folk;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModLoader;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

import java.util.Map;

public final class FolkClient {
    private static Map<ResourceLocation, Look> looks = Map.of();

    private FolkClient() {}

    public static void install(IEventBus modBus) {
        modBus.addListener(OwnLooks::register);
        modBus.addListener((RegisterMenuScreensEvent event) -> event.register(Folk.COOK_MENU.get(), CookScreen::new));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(Folk.TOWNSFOLK.get(), context -> new TownsfolkRenderer(context, looks)));
        modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> {
            looks = ModLoader.postEventWithReturn(new RegisterTownsfolkLooksEvent()).looks;
            event.registerLayerDefinition(TownsfolkModel.PLAIN, () -> TownsfolkModel.create(TownsfolkModel.NO_LOOK));
            looks.forEach((role, look) -> event.registerLayerDefinition(TownsfolkModel.layer(role), () -> TownsfolkModel.create(look)));
        });
    }
}
