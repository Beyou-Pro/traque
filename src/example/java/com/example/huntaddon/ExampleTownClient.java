package com.example.huntaddon;

import dev.wyverncraft.client.hub.RegisterTownsfolkLooksEvent;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** The hat of the healer. Without this class, it would be a player with the skin textures/entity/townsfolk/healer.png. */
@EventBusSubscriber(modid = HuntAddon.ID, value = Dist.CLIENT)
final class ExampleTownClient {
    private ExampleTownClient() {}

    @SubscribeEvent
    static void onLooks(RegisterTownsfolkLooksEvent event) {
        event.register(ExampleTown.HEALER.getId(), body -> body.getChild("head")
                .addOrReplaceChild("hat", CubeListBuilder.create().texOffs(0, 32).addBox(-3, -11, -3, 6, 3, 6), PartPose.ZERO));
    }
}
