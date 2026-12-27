package dev.wyverncraft.client.dummy;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.rules.SparringMove;
import dev.wyverncraft.dummy.SparringDummy;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

final class SparringDummyRenderer extends LivingEntityRenderer<SparringDummy, SparringDummyModel> {
    /** How far the arms go out of the box of the dummy, in blocks. */
    private static final double ARMS = 3;

    SparringDummyRenderer(EntityRendererProvider.Context context) {
        super(context, new SparringDummyModel(context.bakeLayer(SparringDummyModel.LAYER)), 0.7f);
        addLayer(new SparringBand(this, context.bakeLayer(SparringBand.LAYER)));
        addLayer(new Eyes(this));
    }

    @Override
    public ResourceLocation getTextureLocation(SparringDummy dummy) {
        return SparringDummyModel.TEXTURE;
    }

    @Override
    protected boolean shouldShowName(SparringDummy dummy) {
        return dummy.hasCustomName() && dummy == entityRenderDispatcher.crosshairPickEntity && super.shouldShowName(dummy);
    }

    /** The arms can be in sight while the body is not. */
    @Override
    public boolean shouldRender(SparringDummy dummy, Frustum frustum, double x, double y, double z) {
        return super.shouldRender(dummy, frustum, x, y, z) || dummy.move() != null && dummy.shouldRender(x, y, z)
                && frustum.isVisible(dummy.getBoundingBoxForCulling().inflate(ARMS, 1.5, ARMS));
    }

    /** Red eyes that announce the blow no guard can stop, from its first tick until it lands. */
    private static final class Eyes extends RenderLayer<SparringDummy, SparringDummyModel> {
        private static final RenderType GLOW = RenderType.eyes(Wyverncraft.id("textures/entity/sparring_dummy_eyes.png"));

        Eyes(RenderLayerParent<SparringDummy, SparringDummyModel> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, SparringDummy dummy, float limbSwing,
                           float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
            if (dummy.move() != SparringMove.CRUSH || dummy.isInvisible()) {
                return;
            }
            float ticks = dummy.moveTicks(partialTick), end = SparringMove.CRUSH.move().hitsTo() + 1;
            float glow = Math.min(0.55f + ticks / 8, 1 - (ticks - end) / 4);
            if (glow <= 0) {
                return;
            }
            int shade = (int) (255 * Mth.clamp(glow * (0.92f + 0.08f * Mth.sin(ticks * 0.9f)), 0, 1));
            getParentModel().renderToBuffer(pose, buffers.getBuffer(GLOW), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    FastColor.ARGB32.color(255, shade, shade, shade));
        }
    }
}
