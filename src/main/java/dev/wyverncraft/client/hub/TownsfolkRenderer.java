package dev.wyverncraft.client.hub;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.hub.folk.Townsfolk;
import dev.wyverncraft.hub.folk.rules.Gaze;
import dev.wyverncraft.hub.folk.rules.Role;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

import java.util.Arrays;
import java.util.List;

final class TownsfolkRenderer extends MobRenderer<Townsfolk, TownsfolkModel> {
    private static final List<ResourceLocation> TEXTURES = Arrays.stream(Role.values())
            .map(role -> Wyverncraft.id("textures/entity/townsfolk/" + Names.of(role) + ".png")).toList();

    private final List<TownsfolkModel> models;

    TownsfolkRenderer(EntityRendererProvider.Context context) {
        super(context, null, 0.5f);
        models = Arrays.stream(Role.values()).map(role -> new TownsfolkModel(context.bakeLayer(TownsfolkModel.layer(role)))).toList();
        model = models.getFirst();
    }

    @Override
    public void render(Townsfolk one, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        model = models.get(one.role().ordinal());
        super.render(one, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(Townsfolk one) {
        return TEXTURES.get(one.role().ordinal());
    }

    @Override
    protected boolean shouldShowName(Townsfolk one) {
        return entityRenderDispatcher.distanceToSqr(one) < Gaze.NEAR * Gaze.NEAR && super.shouldShowName(one);
    }
}
