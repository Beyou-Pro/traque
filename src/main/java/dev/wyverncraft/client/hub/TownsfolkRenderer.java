package dev.wyverncraft.client.hub;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.wyverncraft.client.hub.RegisterTownsfolkLooksEvent.Look;
import dev.wyverncraft.hub.folk.Townsfolk;
import dev.wyverncraft.hub.folk.rules.Gaze;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

final class TownsfolkRenderer extends MobRenderer<Townsfolk, TownsfolkModel> {
    /** For a role that has no skin, or whose mod is gone. */
    private static final ResourceLocation NOBODY = ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");

    private final Map<ResourceLocation, TownsfolkModel> models = new HashMap<>();
    private final Map<ResourceLocation, ResourceLocation> skins = new HashMap<>();
    private final TownsfolkModel plain;

    TownsfolkRenderer(EntityRendererProvider.Context context, Map<ResourceLocation, Look> looks) {
        super(context, new TownsfolkModel(context.bakeLayer(TownsfolkModel.PLAIN), TownsfolkModel.NO_LOOK), 0.5f);
        plain = model;
        looks.forEach((role, look) -> models.put(role, new TownsfolkModel(context.bakeLayer(TownsfolkModel.layer(role)), look)));
    }

    @Override
    public void render(Townsfolk one, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        model = models.getOrDefault(one.role(), plain);
        super.render(one, yaw, partialTick, pose, buffers, light);
    }

    /** Looked for once: the game makes this renderer again with its resources. */
    @Override
    public ResourceLocation getTextureLocation(Townsfolk one) {
        return skins.computeIfAbsent(one.role(), role -> {
            ResourceLocation skin = role.withPath(name -> "textures/entity/townsfolk/" + name + ".png");
            return Minecraft.getInstance().getResourceManager().getResource(skin).isPresent() ? skin : NOBODY;
        });
    }

    @Override
    protected boolean shouldShowName(Townsfolk one) {
        return entityRenderDispatcher.distanceToSqr(one) < Gaze.NEAR * Gaze.NEAR && super.shouldShowName(one);
    }
}
