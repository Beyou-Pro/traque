package dev.wyverncraft.client.beast;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.wyverncraft.beast.CorvalithSkeleton;
import dev.wyverncraft.beast.CorvalithTail;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;

/** The same boxes as on the beast, lying on the ground. */
final class CorvalithTailRenderer extends EntityRenderer<CorvalithTail> {
    /** Pixels between the ground and the middle of the tail, and how much it leans on its crystals. */
    private static final float HALF = 4, LEANS = 28, TILT = 5;
    private static final float GLOW = 0.3f;

    private final CorvalithModel model;

    CorvalithTailRenderer(EntityRendererProvider.Context context) {
        super(context);
        model = new CorvalithModel(context.bakeLayer(CorvalithModel.LAYER));
        shadowRadius = 0.9f;
    }

    @Override
    public ResourceLocation getTextureLocation(CorvalithTail tail) {
        return CorvalithRenderer.TEXTURE;
    }

    @Override
    protected float getShadowRadius(CorvalithTail tail) {
        return super.getShadowRadius(tail) * tail.getScale();
    }

    @Override
    public void render(CorvalithTail tail, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float scale = tail.getScale() * CorvalithSkeleton.DRAWN, opacity = tail.opacity(partialTick);
        pose.pushPose();
        pose.scale(scale, scale, scale);
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        pose.scale(-1, -1, 1);
        pose.translate(0, -HALF / 16, 0);
        pose.mulPose(Axis.XP.rotationDegrees(TILT));
        pose.mulPose(Axis.ZP.rotationDegrees(LEANS));
        RenderType type = opacity < 1 ? RenderType.entityTranslucent(CorvalithRenderer.TEXTURE) : RenderType.entityCutoutNoCull(CorvalithRenderer.TEXTURE);
        model.drawSeveredTail(pose, buffers.getBuffer(type), light, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color((int) (255 * opacity), 0xFFFFFF));
        float glow = GLOW * opacity;
        model.drawSeveredTail(pose, buffers.getBuffer(CorvalithRenderer.LIGHT), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                FastColor.ARGB32.colorFromFloat(1, glow, glow, glow));
        pose.popPose();
        super.render(tail, yaw, partialTick, pose, buffers, light);
    }
}
