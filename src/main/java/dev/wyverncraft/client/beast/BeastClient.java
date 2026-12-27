package dev.wyverncraft.client.beast;

import dev.wyverncraft.beast.Beasts;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

public final class BeastClient {
    private BeastClient() {}

    public static void install(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> {
            event.registerEntityRenderer(Beasts.CORVALITH.get(), CorvalithRenderer::new);
            event.registerEntityRenderer(Beasts.CORVALITH_TAIL.get(), CorvalithTailRenderer::new);
        });
        modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) ->
                event.registerLayerDefinition(CorvalithModel.LAYER, CorvalithModel::createBodyLayer));
    }
}
