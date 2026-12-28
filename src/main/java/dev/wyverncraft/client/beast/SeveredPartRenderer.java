package dev.wyverncraft.client.beast;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.wyverncraft.api.AddonApi;
import dev.wyverncraft.beast.BeastPart;
import dev.wyverncraft.beast.SeveredPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;

import java.util.Objects;

/** The same boxes as on the beast, lying on the ground. */
@AddonApi
public class SeveredPartRenderer<P extends SeveredPart> extends EntityRenderer<P> {
    private final BeastModel<?> model;
    private final BeastPart.Severed severed;
    private final ResourceLocation texture;
    private final float drawn, half;

    /**
     * @param model one of its own, of the beast that lost it
     * @param part  what was cut
     * @param half  pixels between the ground and the middle of what lies there
     */
    public SeveredPartRenderer(EntityRendererProvider.Context context, BeastModel<?> model, BeastPart part, ResourceLocation texture, float half, float shadow) {
        super(context);
        this.model = model;
        this.severed = Objects.requireNonNull(part.severed());
        this.texture = texture;
        this.drawn = model.drawn();
        this.half = half;
        shadowRadius = shadow;
    }

    @Override
    public ResourceLocation getTextureLocation(P part) {
        return texture;
    }

    @Override
    protected float getShadowRadius(P part) {
        return super.getShadowRadius(part) * part.getScale();
    }

    /** Leans it on one side, if it does not lie flat. */
    protected void lean(PoseStack pose) {}

    /** Draws the boxes, once they are in place. */
    protected void draw(PoseStack pose, MultiBufferSource buffers, float opacity, int light) {
        draw(pose, buffers, opacity < 1 ? RenderType.entityTranslucent(texture) : RenderType.entityCutoutNoCull(texture), light,
                FastColor.ARGB32.color((int) (255 * opacity), 0xFFFFFF));
    }

    protected final void draw(PoseStack pose, MultiBufferSource buffers, RenderType type, int light, int color) {
        model.drawSevered(severed, pose, buffers.getBuffer(type), light, OverlayTexture.NO_OVERLAY, color);
    }

    @Override
    public void render(P part, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float scale = part.getScale() * drawn;
        pose.pushPose();
        pose.scale(scale, scale, scale);
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        pose.scale(-1, -1, 1);
        pose.translate(0, -half / 16, 0);
        lean(pose);
        draw(pose, buffers, part.opacity(partialTick), light);
        pose.popPose();
        super.render(part, yaw, partialTick, pose, buffers, light);
    }
}
