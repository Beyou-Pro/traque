package dev.wyverncraft.client.beast;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.wyverncraft.api.AddonApi;
import dev.wyverncraft.beast.GreatBeast;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** Draws a great beast at its size, and lets its body fade away at the end. */
@AddonApi
public class BeastRenderer<B extends GreatBeast<?, ?>, M extends BeastModel<B>> extends MobRenderer<B, M> {
    private final ResourceLocation texture;

    /**
     * @param texture the whole path, with {@code textures/} and {@code .png}
     * @param shadow  radius under an ordinary one: the scale of each comes on top of it
     */
    public BeastRenderer(EntityRendererProvider.Context context, M model, ResourceLocation texture, float shadow) {
        super(context, model, shadow);
        this.texture = texture;
        addLayer(new WoundGlow<>(this, GreatBeast::isWounded, (beast, shown) -> shown.bonesOf(beast::isWounded)));
    }

    @Override
    public ResourceLocation getTextureLocation(B beast) {
        return texture;
    }

    @Override
    protected void scale(B beast, PoseStack pose, float partialTick) {
        float drawn = beast.species().drawn();
        pose.scale(drawn, drawn, drawn);
    }

    @Override
    public void render(B beast, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(beast, yaw, partialTick, pose, buffers, light);
        shadowStrength = beast.opacity(partialTick);
    }

    @Nullable
    @Override
    protected RenderType getRenderType(B beast, boolean visible, boolean translucent, boolean glowing) {
        return visible && beast.opacity(1) < 1 ? RenderType.entityTranslucent(texture) : super.getRenderType(beast, visible, translucent, glowing);
    }
}
