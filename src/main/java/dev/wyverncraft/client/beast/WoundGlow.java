package dev.wyverncraft.client.beast;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.wyverncraft.Wyverncraft;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Predicate;

/** Open wounds glow red, day and night: their bones are drawn once more, as light over the skin. */
public final class WoundGlow<E extends LivingEntity, M extends HierarchicalModel<E>> extends RenderLayer<E, M> {
    /** Beats this fast, between these strengths. */
    private static final float BEAT = 0.22f, LEAST = 0.55f, MOST = 1;
    /** Skins as light, made when they are first needed. */
    private static final Map<ResourceLocation, ResourceLocation> GLOWS = new HashMap<>();

    private final Predicate<E> wounded;
    private final BiFunction<E, M, Set<ModelPart>> bones;

    /** @param bones those that glow. Not what hangs on them, unless it is there too. */
    public WoundGlow(RenderLayerParent<E, M> parent, Predicate<E> wounded, BiFunction<E, M, Set<ModelPart>> bones) {
        super(parent);
        this.wounded = wounded;
        this.bones = bones;
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, E entity, float limbSwing, float limbSwingAmount, float partialTick,
                       float age, float headYaw, float headPitch) {
        if (!wounded.test(entity) || entity.isInvisible()) {
            return;
        }
        M model = getParentModel();
        Set<ModelPart> shown = bones.apply(entity, model);
        List<ModelPart> hidden = model.root().getAllParts().filter(bone -> !shown.contains(bone) && !bone.skipDraw).toList();
        hidden.forEach(bone -> bone.skipDraw = true);
        float strength = Mth.lerp(0.5f + 0.5f * Mth.sin(age * BEAT), LEAST, MOST);
        model.root().render(pose, buffers.getBuffer(RenderType.eyes(glow(getTextureLocation(entity)))), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                FastColor.ARGB32.colorFromFloat(1, strength, strength * 0.16f, strength * 0.08f));
        hidden.forEach(bone -> bone.skipDraw = false);
    }

    private static ResourceLocation glow(ResourceLocation skin) {
        return GLOWS.computeIfAbsent(skin, WoundGlow::makeGlow);
    }

    /** Grey, brighter where the skin is, black where there is none: light that is added shows nothing there. */
    private static ResourceLocation makeGlow(ResourceLocation skin) {
        var mc = Minecraft.getInstance();
        try (var file = mc.getResourceManager().open(skin)) {
            NativeImage image = NativeImage.read(file);
            for (int x = 0; x < image.getWidth(); x++) {
                for (int y = 0; y < image.getHeight(); y++) {
                    int color = image.getPixelRGBA(x, y);
                    int brightest = Math.max(FastColor.ABGR32.red(color), Math.max(FastColor.ABGR32.green(color), FastColor.ABGR32.blue(color)));
                    int grey = FastColor.ABGR32.alpha(color) < 26 ? 0 : 45 + brightest * 190 / 255;
                    image.setPixelRGBA(x, y, FastColor.ABGR32.color(255, grey, grey, grey));
                }
            }
            ResourceLocation glow = Wyverncraft.id("wound_glow/" + skin.getNamespace() + "/" + skin.getPath());
            mc.getTextureManager().register(glow, new DynamicTexture(image));
            return glow;
        } catch (IOException e) {
            // As light, the skin itself is not far from it.
            return skin;
        }
    }
}
