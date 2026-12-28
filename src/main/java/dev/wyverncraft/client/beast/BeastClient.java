package dev.wyverncraft.client.beast;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.wyverncraft.beast.Beasts;
import dev.wyverncraft.beast.BloodClawBody;
import dev.wyverncraft.beast.GalevoltBody;
import dev.wyverncraft.beast.SeveredPart;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class BeastClient {
    private BeastClient() {}

    public static void install(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> {
            event.registerEntityRenderer(Beasts.CORVALITH.get(), CorvalithRenderer::new);
            event.registerEntityRenderer(Beasts.CORVALITH_TAIL.get(), CorvalithTailRenderer::new);
            event.registerEntityRenderer(Beasts.BLOODCLAW.get(), BloodClawRenderer::new);
            event.registerEntityRenderer(Beasts.BLOODCLAW_TAIL.get(), context -> new SeveredPartRenderer<>(context,
                    new BloodClawModel(context.bakeLayer(BloodClawModel.LAYER)), BloodClawBody.TAIL, BloodClawRenderer.SKIN, 2.5f, 0.5f));
            event.registerEntityRenderer(Beasts.GALEVOLT.get(), GalevoltRenderer::new);
            event.registerEntityRenderer(Beasts.GALEVOLT_TAIL.get(), context -> new SeveredPartRenderer<SeveredPart>(context,
                    new GalevoltModel(context.bakeLayer(GalevoltModel.LAYER)), GalevoltBody.TAIL, GalevoltRenderer.SKIN, 1.3f, 0.9f) {
                /** It is curved: it rests on its middle. */
                @Override
                protected void lean(PoseStack pose) {
                    pose.mulPose(Axis.XP.rotationDegrees(-28));
                }
            });
        });
        modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> {
            event.registerLayerDefinition(CorvalithModel.LAYER, CorvalithModel::createBodyLayer);
            event.registerLayerDefinition(BloodClawModel.LAYER, BloodClawModel::createBodyLayer);
            event.registerLayerDefinition(GalevoltModel.LAYER, GalevoltModel::createBodyLayer);
        });
        NeoForge.EVENT_BUS.addListener(BeastOverlay::onTick);
        NeoForge.EVENT_BUS.addListener(BeastOverlay::onRender);
    }
}
