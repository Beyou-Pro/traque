package dev.wyverncraft.client.beast;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.wyverncraft.beast.CorvalithBody;
import dev.wyverncraft.beast.CorvalithTail;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.FastColor;

/** On its side, its crystals still alight. */
final class CorvalithTailRenderer extends SeveredPartRenderer<CorvalithTail> {
    /** How much it leans on its crystals. */
    private static final float LEANS = 28, TILT = 5;
    private static final float GLOW = 0.3f;

    CorvalithTailRenderer(EntityRendererProvider.Context context) {
        super(context, new CorvalithModel(context.bakeLayer(CorvalithModel.LAYER)), CorvalithBody.TAIL, CorvalithRenderer.TEXTURE, 4, 0.9f);
    }

    @Override
    protected void lean(PoseStack pose) {
        pose.mulPose(Axis.XP.rotationDegrees(TILT));
        pose.mulPose(Axis.ZP.rotationDegrees(LEANS));
    }

    @Override
    protected void draw(PoseStack pose, MultiBufferSource buffers, float opacity, int light) {
        super.draw(pose, buffers, opacity, light);
        float glow = GLOW * opacity;
        draw(pose, buffers, CorvalithRenderer.LIGHT, LightTexture.FULL_BRIGHT, FastColor.ARGB32.colorFromFloat(1, glow, glow, glow));
    }
}
