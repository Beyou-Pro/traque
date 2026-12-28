package dev.wyverncraft.client.hub;

import dev.wyverncraft.hub.folk.Folk;
import dev.wyverncraft.hub.folk.rules.Role;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

public final class FolkClient {
    private FolkClient() {}

    public static void install(IEventBus modBus) {
        modBus.addListener((RegisterMenuScreensEvent event) -> event.register(Folk.COOK_MENU.get(), CookScreen::new));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> event.registerEntityRenderer(Folk.TOWNSFOLK.get(), TownsfolkRenderer::new));
        modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> {
            for (Role role : Role.values()) {
                event.registerLayerDefinition(TownsfolkModel.layer(role), () -> TownsfolkModel.create(role));
            }
        });
    }
}
