package dev.traque.client.dummy;

import dev.traque.dummy.TrainingDummies;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class DummyClient {
    private DummyClient() {}

    public static void install(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(TrainingDummies.ENTITY.get(), TrainingDummyRenderer::new));
        modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) ->
                event.registerLayerDefinition(TrainingDummyModel.LAYER, TrainingDummyModel::createBodyLayer));
        NeoForge.EVENT_BUS.addListener(DamageNumbers::onTick);
        NeoForge.EVENT_BUS.addListener(DamageNumbers::onRender);
    }
}
