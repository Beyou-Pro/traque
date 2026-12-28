package com.example.huntaddon.client;

import com.example.huntaddon.ExampleBeasts;
import com.example.huntaddon.HuntAddon;
import com.example.huntaddon.beast.Cairnhorn;
import com.example.huntaddon.beast.CairnhornPoses;
import dev.wyverncraft.client.Geometry;
import dev.wyverncraft.client.beast.BeastModel;
import dev.wyverncraft.client.beast.BeastRenderer;
import dev.wyverncraft.client.beast.SeveredPartRenderer;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** How the Cairnhorn is drawn. */
@EventBusSubscriber(modid = HuntAddon.ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
final class ExampleBeastsClient {
    private static final ModelLayerLocation LAYER = new ModelLayerLocation(HuntAddon.id("cairnhorn"), "main");
    private static final ResourceLocation TEXTURE = HuntAddon.id("textures/entity/cairnhorn.png");

    private ExampleBeastsClient() {}

    /** The poses are those of the species. Only what never stops, and hurts nobody, is added here. */
    private static final class Model extends BeastModel<Cairnhorn> {
        Model(ModelPart root) {
            super(root, Cairnhorn.SPECIES);
        }

        @Override
        protected void breathe(float[] pose, float age) {
            pose[CairnhornPoses.TAIL] += 4 * Mth.sin(age * 0.07f);
        }

        @Override
        protected void walk(float[] pose, float swing, float amount) {
            pose[CairnhornPoses.STRIDE] += 35 * Mth.cos(swing * 0.6f) * amount;
        }
    }

    @SubscribeEvent
    static void onLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(LAYER, () -> Geometry.read(HuntAddon.id("cairnhorn")));
    }

    @SubscribeEvent
    static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ExampleBeasts.CAIRNHORN.get(),
                context -> new BeastRenderer<>(context, new Model(context.bakeLayer(LAYER)), TEXTURE, 1));
        event.registerEntityRenderer(ExampleBeasts.CAIRNHORN_TAIL.get(),
                context -> new SeveredPartRenderer<>(context, new Model(context.bakeLayer(LAYER)), Cairnhorn.TAIL, TEXTURE, 4, 0.7f));
    }
}
