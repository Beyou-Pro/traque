package dev.wyverncraft.client.dummy;

import dev.wyverncraft.client.beast.WoundGlow;
import dev.wyverncraft.dummy.TrainingDummy;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class TrainingDummyRenderer extends LivingEntityRenderer<TrainingDummy, TrainingDummyModel<TrainingDummy>> {
    private static final float HIT_LEAN = 0.3f;
    private static final int HIT_TICKS = 10;

    TrainingDummyRenderer(EntityRendererProvider.Context context) {
        super(context, new Wobbling(context.bakeLayer(TrainingDummyModel.LAYER)), 0.4f);
        addLayer(new WoundGlow<>(this, TrainingDummy::isWounded, (dummy, model) -> model.stones()));
    }

    @Override
    public ResourceLocation getTextureLocation(TrainingDummy dummy) {
        return TrainingDummyModel.TEXTURE;
    }

    /** Living entities show their type as a name by default. Only a chosen name is worth it, when looked at. */
    @Override
    protected boolean shouldShowName(TrainingDummy dummy) {
        return dummy.hasCustomName() && dummy == entityRenderDispatcher.crosshairPickEntity && super.shouldShowName(dummy);
    }

    /** Sways back and forth after a hit. */
    private static final class Wobbling extends TrainingDummyModel<TrainingDummy> {
        private Wobbling(ModelPart root) {
            super(root);
        }

        @Override
        public void setupAnim(TrainingDummy dummy, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            super.setupAnim(dummy, limbSwing, limbSwingAmount, age, headYaw, headPitch);
            float left = dummy.hurtTime - (age - dummy.tickCount);
            if (left > 0) {
                float progress = 1 - left / HIT_TICKS;
                wobble(HIT_LEAN * Mth.sin(progress * Mth.TWO_PI) * (1 - progress), 0);
            }
        }
    }
}
