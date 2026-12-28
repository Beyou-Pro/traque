package dev.wyverncraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.wyverncraft.armour.BeltItem;
import dev.wyverncraft.armour.Look;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.equipment.Place;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

import java.util.HashMap;
import java.util.Map;

/** The belt on the body. The game draws the other pieces, see {@link ArmourModel}. */
final class BeltLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private final Map<Look, ArmourModel> models = new HashMap<>();

    private BeltLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    /** Call once from the client mod constructor. */
    static void install(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.AddLayers event) -> {
            for (var skin : event.getSkins()) {
                if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                    renderer.addLayer(new BeltLayer(renderer));
                }
            }
        });
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
        var stack = Equipment.of(player).get(Place.BELT);
        if (stack.getItem() instanceof BeltItem item) {
            var model = models.computeIfAbsent(item.look, look -> ArmourModel.of(look, "belt"));
            model.follow(getParentModel(), player);
            model.body.render(pose, buffers.getBuffer(RenderType.armorCutoutNoCull(item.look.texture())), light, OverlayTexture.NO_OVERLAY);
            if (stack.hasFoil()) {
                model.body.render(pose, buffers.getBuffer(RenderType.armorEntityGlint()), light, OverlayTexture.NO_OVERLAY);
            }
        }
    }
}
