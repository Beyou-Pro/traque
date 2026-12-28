package dev.wyverncraft.client.beast;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.BloodClaw;
import dev.wyverncraft.beast.rules.BloodClawTemper.Mood;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

final class BloodClawRenderer extends BeastRenderer<BloodClaw, BloodClawModel> {
    static final ResourceLocation SKIN = Wyverncraft.id("textures/entity/bloodclaw.png");
    private static final ResourceLocation FURY = Wyverncraft.id("textures/entity/bloodclaw_fury.png");
    private static final RenderType LIGHT = RenderType.eyes(Wyverncraft.id("textures/entity/bloodclaw_glow.png"));
    /** Of an ordinary one: the scale of each comes on top of it. */
    private static final float SHADOW = 1.3f;

    BloodClawRenderer(EntityRendererProvider.Context context) {
        super(context, new BloodClawModel(context.bakeLayer(BloodClawModel.LAYER)), SKIN, SHADOW);
        addLayer(new Veins(this));
    }

    @Override
    public ResourceLocation getTextureLocation(BloodClaw beast) {
        return isFurious(beast) ? FURY : SKIN;
    }

    private static boolean isFurious(BloodClaw beast) {
        return beast.mood() == Mood.FURY && beast.isAlive();
    }

    /** In its fury, its eyes and its veins light up with each beat of its heart. */
    private static final class Veins extends RenderLayer<BloodClaw, BloodClawModel> {
        Veins(RenderLayerParent<BloodClaw, BloodClawModel> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, BloodClaw beast, float limbSwing, float limbSwingAmount, float partialTick,
                           float age, float headYaw, float headPitch) {
            if (beast.isInvisible() || !isFurious(beast)) {
                return;
            }
            // Two beats close together, then a rest.
            float time = age % 16, beat = Math.max(Mth.sin(Math.min(time / 5, 1) * Mth.PI), 0.7f * Mth.sin(Mth.clamp((time - 5) / 5, 0, 1) * Mth.PI));
            float strength = 0.55f + 0.45f * beat;
            getParentModel().renderToBuffer(pose, buffers.getBuffer(LIGHT), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    FastColor.ARGB32.colorFromFloat(1, strength, strength, strength));
        }
    }
}
