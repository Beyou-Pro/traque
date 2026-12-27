package dev.wyverncraft.client.beast;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.Corvalith;
import dev.wyverncraft.beast.CorvalithSkeleton;
import dev.wyverncraft.beast.rules.CorvalithMove;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

final class CorvalithRenderer extends MobRenderer<Corvalith, CorvalithModel> {
    static final ResourceLocation TEXTURE = Wyverncraft.id("textures/entity/corvalith.png");
    static final RenderType LIGHT = RenderType.eyes(Wyverncraft.id("textures/entity/corvalith_glow.png"));
    /** Of an ordinary one: the scale of each comes on top of it. */
    private static final float SHADOW = 1.5f;

    CorvalithRenderer(EntityRendererProvider.Context context) {
        super(context, new CorvalithModel(context.bakeLayer(CorvalithModel.LAYER)), SHADOW);
        addLayer(new Glow(this));
    }

    @Override
    public ResourceLocation getTextureLocation(Corvalith beast) {
        return TEXTURE;
    }

    @Override
    protected void scale(Corvalith beast, PoseStack pose, float partialTick) {
        pose.scale(CorvalithSkeleton.DRAWN, CorvalithSkeleton.DRAWN, CorvalithSkeleton.DRAWN);
    }

    @Override
    public void render(Corvalith beast, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(beast, yaw, partialTick, pose, buffers, light);
        shadowStrength = beast.opacity(partialTick);
    }

    @Nullable
    @Override
    protected RenderType getRenderType(Corvalith beast, boolean visible, boolean translucent, boolean glowing) {
        return visible && beast.opacity(1) < 1 ? RenderType.entityTranslucent(TEXTURE) : super.getRenderType(beast, visible, translucent, glowing);
    }

    /** Eyes and crystals. They flare up before the crystals burst, and turn red before the heavy blow. */
    private static final class Glow extends RenderLayer<Corvalith, CorvalithModel> {
        private static final float QUIET = 0.45f, DIES_IN = 60;

        Glow(RenderLayerParent<Corvalith, CorvalithModel> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, Corvalith beast, float limbSwing,
                           float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
            if (beast.isInvisible() || beast.corpseTicks(partialTick) >= DIES_IN) {
                return;
            }
            CorvalithMove move = beast.move();
            float flare = 0;
            if (move == CorvalithMove.SHARDS || move == CorvalithMove.POUNCE) {
                float ticks = beast.moveTicks(partialTick), end = move.move().hitsTo();
                flare = Mth.clamp(Math.min(ticks / 10, 1 - (ticks - end) / 8), 0, 1) * (0.85f + 0.15f * Mth.sin(ticks * 0.9f));
            }
            float strength = Mth.lerp(flare, QUIET + 0.05f * Mth.sin(age * 0.08f), 1);
            strength *= 1 - beast.corpseTicks(partialTick) / DIES_IN;
            float cold = move == CorvalithMove.POUNCE ? strength * (1 - 0.75f * flare) : strength;
            getParentModel().renderToBuffer(pose, buffers.getBuffer(LIGHT), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    FastColor.ARGB32.colorFromFloat(1, strength, cold, cold));
        }
    }
}
