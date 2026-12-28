package dev.wyverncraft.client.beast;

import dev.wyverncraft.beast.Beasts;
import dev.wyverncraft.beast.BloodClawBody;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

public final class BeastClient {
    private BeastClient() {}

    public static void install(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> {
            event.registerEntityRenderer(Beasts.CORVALITH.get(), CorvalithRenderer::new);
            event.registerEntityRenderer(Beasts.CORVALITH_TAIL.get(), CorvalithTailRenderer::new);
            event.registerEntityRenderer(Beasts.BLOODCLAW.get(), BloodClawRenderer::new);
            event.registerEntityRenderer(Beasts.BLOODCLAW_TAIL.get(), context -> new SeveredPartRenderer<>(context,
                    new BloodClawModel(context.bakeLayer(BloodClawModel.LAYER)), BloodClawBody.TAIL, BloodClawRenderer.SKIN, 2.5f, 0.5f));
        });
        modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> {
            event.registerLayerDefinition(CorvalithModel.LAYER, CorvalithModel::createBodyLayer);
            event.registerLayerDefinition(BloodClawModel.LAYER, BloodClawModel::createBodyLayer);
        });
    }
}
